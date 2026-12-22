package com.riderfoods.verification;

import com.riderfoods.auth.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rider_verification_submissions")
public class RiderVerificationSubmission {
    @Id
    @Column(length = 36, nullable = false, updatable = false)
    private String id = UUID.randomUUID().toString();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rider_id", nullable = false)
    private UserAccount rider;

    @Enumerated(EnumType.STRING)
    @Column(name = "document_type", length = 16, nullable = false)
    private RiderDocumentType documentType;

    @Column(name = "selfie_content_type", length = 32, nullable = false)
    private String selfieContentType;

    @Column(name = "document_content_type", length = 32, nullable = false)
    private String documentContentType;

    @Lob
    @Column(name = "selfie_ciphertext", columnDefinition = "MEDIUMBLOB")
    private byte[] selfieCiphertext;

    @Lob
    @Column(name = "document_ciphertext", columnDefinition = "MEDIUMBLOB")
    private byte[] documentCiphertext;

    @Enumerated(EnumType.STRING)
    @Column(length = 24, nullable = false)
    private RiderVerificationStatus status;

    @Column(name = "consent_at", nullable = false)
    private Instant consentAt;

    @Column(name = "consent_version", length = 24, nullable = false)
    private String consentVersion;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    @Column(name = "reviewed_by", length = 80)
    private String reviewedBy;

    @Column(name = "review_note", length = 300)
    private String reviewNote;

    @Column(name = "contact_confirmed", nullable = false)
    private boolean contactConfirmed;

    protected RiderVerificationSubmission() {}

    public RiderVerificationSubmission(
        UserAccount rider,
        RiderDocumentType documentType,
        String selfieContentType,
        String documentContentType,
        byte[] selfieCiphertext,
        byte[] documentCiphertext,
        Instant consentAt,
        String consentVersion
    ) {
        this.rider = rider;
        this.documentType = documentType;
        this.selfieContentType = selfieContentType;
        this.documentContentType = documentContentType;
        this.selfieCiphertext = selfieCiphertext;
        this.documentCiphertext = documentCiphertext;
        this.status = RiderVerificationStatus.PENDING_REVIEW;
        this.consentAt = consentAt;
        this.consentVersion = consentVersion;
        this.submittedAt = Instant.now();
    }

    public void review(
        RiderVerificationStatus decision,
        String reviewer,
        String note,
        boolean contactConfirmed
    ) {
        this.status = decision;
        this.reviewedBy = reviewer;
        this.reviewNote = note;
        this.reviewedAt = Instant.now();
        this.contactConfirmed = contactConfirmed;
        this.selfieCiphertext = null;
        this.documentCiphertext = null;
    }

    public String getId() { return id; }
    public UserAccount getRider() { return rider; }
    public RiderDocumentType getDocumentType() { return documentType; }
    public String getSelfieContentType() { return selfieContentType; }
    public String getDocumentContentType() { return documentContentType; }
    public byte[] getSelfieCiphertext() { return selfieCiphertext; }
    public byte[] getDocumentCiphertext() { return documentCiphertext; }
    public RiderVerificationStatus getStatus() { return status; }
    public Instant getConsentAt() { return consentAt; }
    public String getConsentVersion() { return consentVersion; }
    public Instant getSubmittedAt() { return submittedAt; }
    public Instant getReviewedAt() { return reviewedAt; }
    public String getReviewedBy() { return reviewedBy; }
    public String getReviewNote() { return reviewNote; }
    public boolean isContactConfirmed() { return contactConfirmed; }
}
