package com.riderfoods.verification;

import com.riderfoods.api.ApiException;
import com.riderfoods.auth.AccountRole;
import com.riderfoods.auth.IdentityStatus;
import com.riderfoods.auth.UserAccount;
import com.riderfoods.auth.UserAccountRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class ManualRiderVerificationService {
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;
    private static final String CONSENT_VERSION = "manual-review-v1";
    private static final List<String> ALLOWED_TYPES = List.of("image/jpeg", "image/png");

    private final RiderVerificationSubmissionRepository submissions;
    private final UserAccountRepository accounts;
    private final SecureRandom secureRandom = new SecureRandom();
    private final String encodedEncryptionKey;

    public ManualRiderVerificationService(
        RiderVerificationSubmissionRepository submissions,
        UserAccountRepository accounts,
        @Value("${app.manual-review.encryption-key:}") String encodedEncryptionKey
    ) {
        this.submissions = submissions;
        this.accounts = accounts;
        this.encodedEncryptionKey = encodedEncryptionKey;
    }

    @Transactional(readOnly = true)
    public VerificationStatus status(String riderId) {
        return submissions.findFirstByRider_IdOrderBySubmittedAtDesc(riderId)
            .map(this::statusFor)
            .orElseGet(() -> new VerificationStatus("NOT_SUBMITTED", null, null));
    }

    @Transactional
    public VerificationStatus submit(
        String riderId,
        String rawDocumentType,
        boolean consent,
        MultipartFile selfie,
        MultipartFile document
    ) {
        if (!consent) throw new ApiException(400, "Consent is required before submitting photos for manual review.");
        requireEncryptionKey();
        RiderDocumentType documentType;
        try {
            documentType = RiderDocumentType.valueOf(rawDocumentType);
        } catch (RuntimeException exception) {
            throw new ApiException(400, "Choose Aadhaar or PAN as the document type.");
        }
        UserAccount rider = accounts.findById(riderId)
            .filter(account -> account.getRole() == AccountRole.RIDER)
            .orElseThrow(() -> new ApiException(403, "A rider account is required to submit verification."));
        if (rider.getIdentityStatus() == IdentityStatus.VERIFIED) {
            throw new ApiException(409, "This rider account has already been approved.");
        }
        byte[] selfieBytes = readImage(selfie, "selfie");
        byte[] documentBytes = readImage(document, "document");
        String selfieType = detectType(selfieBytes);
        String documentTypeDetected = detectType(documentBytes);
        if (submissions.findFirstByRider_IdOrderBySubmittedAtDesc(riderId)
            .map(row -> row.getStatus() == RiderVerificationStatus.PENDING_REVIEW)
            .orElse(false)) {
            throw new ApiException(409, "A verification submission is already waiting for review.");
        }
        RiderVerificationSubmission submission = new RiderVerificationSubmission(
            rider,
            documentType,
            selfieType,
            documentTypeDetected,
            encrypt(selfieBytes, riderId, "selfie"),
            encrypt(documentBytes, riderId, "document"),
            Instant.now(),
            CONSENT_VERSION
        );
        submissions.save(submission);
        rider.setIdentityStatus(IdentityStatus.PENDING_REVIEW);
        return statusFor(submission);
    }

    @Transactional(readOnly = true)
    public List<ReviewQueueItem> pendingReviews() {
        return submissions.findByStatusOrderBySubmittedAtAsc(RiderVerificationStatus.PENDING_REVIEW).stream()
            .map(submission -> new ReviewQueueItem(
                submission.getId(),
                submission.getRider().getId(),
                submission.getRider().getFullName(),
                submission.getRider().getPhone(),
                submission.getDocumentType(),
                submission.getSubmittedAt()
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public ReviewImage reviewImage(String submissionId, boolean selfie) {
        RiderVerificationSubmission submission = pendingSubmission(submissionId);
        byte[] encrypted = selfie ? submission.getSelfieCiphertext() : submission.getDocumentCiphertext();
        String contentType = selfie ? submission.getSelfieContentType() : submission.getDocumentContentType();
        if (encrypted == null) throw new ApiException(410, "The review image is no longer available.");
        return new ReviewImage(decrypt(encrypted, submission.getRider().getId(), selfie ? "selfie" : "document"), contentType);
    }

    @Transactional
    public VerificationStatus decide(
        String submissionId,
        String reviewer,
        boolean approve,
        boolean contactConfirmed,
        String rejectionReason
    ) {
        RiderVerificationSubmission submission = pendingSubmission(submissionId);
        if (approve && !contactConfirmed) {
            throw new ApiException(400, "Confirm that you contacted the rider before approving.");
        }
        if (!approve && (rejectionReason == null
            || !List.of("IMAGE_UNCLEAR", "DOCUMENT_UNCLEAR", "DETAILS_MISMATCH", "OTHER").contains(rejectionReason))) {
            throw new ApiException(400, "Choose a reason for rejecting this submission.");
        }
        RiderVerificationStatus decision = approve
            ? RiderVerificationStatus.APPROVED
            : RiderVerificationStatus.REJECTED;
        submission.review(decision, reviewer, approve ? null : rejectionReason, contactConfirmed);
        UserAccount rider = submission.getRider();
        if (approve) rider.approveManualVerification();
        else rider.rejectManualVerification();
        return statusFor(submission);
    }

    private RiderVerificationSubmission pendingSubmission(String id) {
        return submissions.findById(id)
            .filter(submission -> submission.getStatus() == RiderVerificationStatus.PENDING_REVIEW)
            .orElseThrow(() -> new ApiException(404, "Pending verification submission not found."));
    }

    private VerificationStatus statusFor(RiderVerificationSubmission submission) {
        return new VerificationStatus(
            submission.getStatus().name(),
            submission.getSubmittedAt(),
            submission.getReviewNote()
        );
    }

    private byte[] readImage(MultipartFile file, String label) {
        if (file == null || file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
            throw new ApiException(400, "Choose a " + label + " image up to 5 MB.");
        }
        try {
            byte[] bytes = file.getBytes();
            if (!ALLOWED_TYPES.contains(detectType(bytes))) {
                throw new ApiException(400, "Use a JPEG or PNG " + label + " image.");
            }
            validateImageDimensions(bytes, label);
            return bytes;
        } catch (IOException exception) {
            throw new ApiException(400, "Could not read the " + label + " image.");
        }
    }

    private static String detectType(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xff) == 0xff && (bytes[1] & 0xff) == 0xd8
            && (bytes[2] & 0xff) == 0xff) return "image/jpeg";
        if (bytes.length >= 8
            && Arrays.equals(Arrays.copyOf(bytes, 8), new byte[] {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a})) {
            return "image/png";
        }
        throw new ApiException(400, "Use a JPEG or PNG image.");
    }

    private static void validateImageDimensions(byte[] bytes, String label) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            if (input == null) throw new ApiException(400, "The " + label + " is not a readable image.");
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) throw new ApiException(400, "The " + label + " is not a readable image.");
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width > 8192 || height > 8192
                    || (long) width * height > 40_000_000L) {
                    throw new ApiException(400, "The " + label + " dimensions are too large.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ApiException(400, "The " + label + " is not a readable image.");
        }
    }

    private byte[] encrypt(byte[] plaintext, String riderId, String imageType) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, encryptionKey(), new GCMParameterSpec(GCM_TAG_BITS, iv));
            cipher.updateAAD(associatedData(riderId, imageType));
            byte[] ciphertext = cipher.doFinal(plaintext);
            byte[] result = Arrays.copyOf(iv, iv.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, result, iv.length, ciphertext.length);
            return result;
        } catch (GeneralSecurityException exception) {
            throw new ApiException(503, "Secure image storage is unavailable.");
        }
    }

    private byte[] decrypt(byte[] ciphertext, String riderId, String imageType) {
        try {
            byte[] iv = Arrays.copyOf(ciphertext, GCM_IV_BYTES);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                Cipher.DECRYPT_MODE,
                encryptionKey(),
                new GCMParameterSpec(GCM_TAG_BITS, iv)
            );
            cipher.updateAAD(associatedData(riderId, imageType));
            return cipher.doFinal(ciphertext, GCM_IV_BYTES, ciphertext.length - GCM_IV_BYTES);
        } catch (GeneralSecurityException | IndexOutOfBoundsException exception) {
            throw new ApiException(500, "The stored verification image could not be decrypted.");
        }
    }

    private static byte[] associatedData(String riderId, String imageType) {
        return (riderId + ":" + imageType).getBytes(StandardCharsets.UTF_8);
    }

    private SecretKeySpec encryptionKey() {
        requireEncryptionKey();
        try {
            return new SecretKeySpec(Base64.getDecoder().decode(encodedEncryptionKey), "AES");
        } catch (IllegalArgumentException exception) {
            throw new ApiException(503, "Manual review encryption key must be Base64-encoded.");
        }
    }

    private void requireEncryptionKey() {
        if (encodedEncryptionKey.isBlank()) {
            throw new ApiException(503, "Manual review encryption is not configured.");
        }
        try {
            if (Base64.getDecoder().decode(encodedEncryptionKey).length != 32) {
                throw new ApiException(503, "Manual review encryption key must contain 32 bytes.");
            }
        } catch (IllegalArgumentException exception) {
            throw new ApiException(503, "Manual review encryption key must be Base64-encoded.");
        }
    }

    public record VerificationStatus(String status, Instant submittedAt, String rejectionReason) {}
    public record ReviewQueueItem(
        String id,
        String riderId,
        String riderName,
        String riderPhone,
        RiderDocumentType documentType,
        Instant submittedAt
    ) {}
    public record ReviewImage(byte[] bytes, String contentType) {}
}
