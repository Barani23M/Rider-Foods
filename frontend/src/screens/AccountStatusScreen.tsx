import { useEffect, useState, type FormEvent } from "react";
import { api } from "../api";
import LiveLocationMap from "../components/LiveLocationMap";

type Account = {
  id: string;
  name: string;
  phone: string;
  role: "RIDER" | "CUSTOMER";
  registrationStatus: "PENDING_VERIFICATION" | "VERIFIED";
  identityStatus: "NOT_STARTED" | "PENDING_REVIEW" | "REJECTED" | "VERIFIED";
  createdAt: string;
};

type VerificationStatus = {
  status: "NOT_SUBMITTED" | "PENDING_REVIEW" | "APPROVED" | "REJECTED";
  submittedAt: string | null;
  rejectionReason: string | null;
};

type Props = {
  account: Account;
  busy: boolean;
  error: string;
  localPreview: boolean;
  onOpenPreview: () => void;
  onLogout: () => void;
  onVerificationApproved: () => void;
};

const rejectionMessages: Record<string, string> = {
  IMAGE_UNCLEAR: "The selfie was unclear. Please capture a new one in good lighting.",
  DOCUMENT_UNCLEAR: "The document photo was unclear. Please capture a sharper image.",
  DETAILS_MISMATCH: "The reviewer could not confirm the submitted details. Contact support before resubmitting.",
  OTHER: "The reviewer requested a new submission. Contact support if you need help.",
};

export default function AccountStatusScreen({
  account,
  busy,
  error,
  localPreview,
  onOpenPreview,
  onLogout,
  onVerificationApproved,
}: Props) {
  const [helpOpen, setHelpOpen] = useState(false);
  const [documentType, setDocumentType] = useState<"AADHAAR" | "PAN">("AADHAAR");
  const [selfie, setSelfie] = useState<File | null>(null);
  const [document, setDocument] = useState<File | null>(null);
  const [consent, setConsent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [verificationError, setVerificationError] = useState("");
  const [verificationStatus, setVerificationStatus] = useState<VerificationStatus["status"]>(
    account.identityStatus === "VERIFIED"
      ? "APPROVED"
      : account.identityStatus === "PENDING_REVIEW" || account.identityStatus === "REJECTED"
        ? account.identityStatus
        : "NOT_SUBMITTED",
  );
  const [rejectionReason, setRejectionReason] = useState<string | null>(null);
  const supportEmail = import.meta.env.VITE_SUPPORT_EMAIL?.trim();

  async function refreshVerificationStatus() {
    try {
      const status = await api<VerificationStatus>("/api/rider/verification");
      setVerificationStatus(status.status);
      setRejectionReason(status.rejectionReason);
      setVerificationError("");
      if (status.status === "APPROVED") onVerificationApproved();
    } catch (cause) {
      setVerificationError(cause instanceof Error ? cause.message : "Could not check the review status.");
    }
  }

  useEffect(() => {
    void refreshVerificationStatus();
  }, []);

  useEffect(() => {
    if (verificationStatus !== "PENDING_REVIEW") return;
    const timer = window.setInterval(() => { void refreshVerificationStatus(); }, 20_000);
    return () => window.clearInterval(timer);
  }, [verificationStatus]);

  async function submitVerification(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setVerificationError("");
    if (!selfie || !document) {
      setVerificationError("Capture a selfie and a photo of the front of your chosen document.");
      return;
    }
    if (!consent) {
      setVerificationError("Please read and accept the manual-review consent.");
      return;
    }
    setSubmitting(true);
    try {
      const form = new FormData();
      form.set("documentType", documentType);
      form.set("consent", "true");
      form.set("selfie", selfie);
      form.set("document", document);
      const result = await api<VerificationStatus>("/api/rider/verification", {
        method: "POST",
        body: form,
      });
      setVerificationStatus(result.status);
      setRejectionReason(result.rejectionReason);
      setSelfie(null);
      setDocument(null);
      setConsent(false);
    } catch (cause) {
      setVerificationError(cause instanceof Error ? cause.message : "Could not submit the photos for review.");
    } finally {
      setSubmitting(false);
    }
  }

  function signOut(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onLogout();
  }

  const needsSubmission = verificationStatus === "NOT_SUBMITTED" || verificationStatus === "REJECTED";

  return (
    <main className="account-status-page">
      <section className="account-status-card">
        <a className="brand account-status-brand" href="#" onClick={(event) => event.preventDefault()} aria-label="Rider Foods">
          <span className="brand-mark">r.</span>
          <span>Rider<span className="brand-light">Foods</span></span>
        </a>
        <div className="account-status-icon" aria-hidden="true">✓</div>
        <p className="section-kicker">RIDER PARTNER ACCOUNT</p>
        <h1>Account created</h1>
        <p className="account-status-intro">
          You’re signed in, {account.name}. Send a selfie and one identity document for a manual Rider Foods review. Rider services stay unavailable until an admin approves your account.
        </p>

        <div className="account-details">
          <div><span>Mobile number</span><strong>+91 {account.phone}</strong></div>
          <div><span>Account type</span><strong>{account.role === "RIDER" ? "Rider partner" : "Customer"}</strong></div>
        </div>

        <div className="account-verification-list">
          <div>
            <span className="account-verification-icon">1</span>
            <span><strong>Contact confirmation</strong><small>An admin will contact you as part of the manual review.</small></span>
            <span className="account-pending-pill">{verificationStatus === "APPROVED" ? "DONE" : "PENDING"}</span>
          </div>
        </div>

        <section className="identity-journey" aria-labelledby="identity-journey-title">
          <p className="section-kicker">RIDER IDENTITY CHECK</p>
          <h2 id="identity-journey-title">Manual document review</h2>
          <p className="identity-journey-intro">
            This is a manual review by Rider Foods, not an Aadhaar/ PAN issuer check, official eKYC, liveness detection, or a guarantee of document authenticity.
          </p>

          {verificationStatus === "PENDING_REVIEW" && (
            <div className="identity-provider-notice" role="status">
              <strong>Submission received · waiting for admin approval</strong>
              <span>Your photos are encrypted in storage and can only be viewed by the configured manual-review admin. Active application copies are deleted after a decision.</span>
            </div>
          )}
          {verificationStatus === "APPROVED" && (
            <div className="identity-provider-notice identity-approved-notice" role="status">
              <strong>Manual review approved</strong>
              <span>Your account is approved. The submitted photos have been removed from the active review record.</span>
            </div>
          )}
          {verificationStatus === "REJECTED" && (
            <div className="identity-provider-notice" role="status">
              <strong>New photos requested</strong>
              <span>{rejectionMessages[rejectionReason ?? "OTHER"]}</span>
            </div>
          )}

          {needsSubmission && (
            <form className="manual-verification-form" onSubmit={(event) => void submitVerification(event)}>
              <label className="manual-field">
                <span>Identity document</span>
                <select value={documentType} onChange={(event) => setDocumentType(event.target.value as "AADHAAR" | "PAN")}>
                  <option value="AADHAAR">Aadhaar</option>
                  <option value="PAN">PAN</option>
                </select>
                <small>Choose one document. Upload only the front side; do not enter the document number.</small>
              </label>
              <label className="manual-field">
                <span>Selfie photo</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png"
                  capture="user"
                  onChange={(event) => setSelfie(event.target.files?.[0] ?? null)}
                />
                <small>{selfie ? selfie.name : "Take a clear, current photo in good lighting (JPEG or PNG, up to 5 MB)."}</small>
              </label>
              <label className="manual-field">
                <span>{documentType === "AADHAAR" ? "Aadhaar" : "PAN"} photo · front</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png"
                  capture="environment"
                  onChange={(event) => setDocument(event.target.files?.[0] ?? null)}
                />
                <small>{document ? document.name : "Take a clear photo of the document front (JPEG or PNG, up to 5 MB)."}</small>
              </label>
              <label className="manual-consent">
                <input type="checkbox" checked={consent} onChange={(event) => setConsent(event.target.checked)} />
                <span>I consent to Rider Foods' configured admin viewing these photos for manual onboarding review. I understand this is not official Aadhaar/PAN verification. Photos are encrypted and removed from the active review record after the decision.</span>
              </label>
              <button type="submit" className="identity-start-button manual-submit-button" disabled={submitting || !consent}>
                {submitting ? "Submitting securely…" : "Submit for manual review"}
              </button>
            </form>
          )}

          {verificationStatus === "PENDING_REVIEW" && (
            <button type="button" className="identity-help-button" disabled={refreshing} onClick={() => {
              setRefreshing(true);
              void refreshVerificationStatus().finally(() => setRefreshing(false));
            }}>
              {refreshing ? "Checking…" : "Refresh review status"}
            </button>
          )}
          {supportEmail ? (
            <a className="identity-help-button" href={`mailto:${supportEmail}?subject=Rider%20onboarding%20help`}>
              Contact help
            </a>
          ) : (
            <button type="button" className="identity-help-button" onClick={() => setHelpOpen(true)}>
              Contact help
            </button>
          )}
          {!supportEmail && <p className="identity-help-note">Support email is not configured. Contact your Rider Foods administrator for onboarding help.</p>}

          {helpOpen && (
            <div className="identity-help-dialog-backdrop" onMouseDown={(event) => {
              if (event.target === event.currentTarget) setHelpOpen(false);
            }}>
              <section className="identity-help-dialog" role="dialog" aria-modal="true" aria-labelledby="identity-help-title">
                <button type="button" onClick={() => setHelpOpen(false)} aria-label="Close help">×</button>
                <h3 id="identity-help-title">Onboarding help</h3>
                <p>Rider Foods has not configured a support contact yet. Do not send Aadhaar, PAN, or selfie images by email or chat.</p>
              </section>
            </div>
          )}
        </section>

        <div className="account-status-note">
          Review is performed by a Rider Foods admin; uploading photos does not mean they are officially verified. Don’t upload anyone else’s documents.
        </div>

        {account.role === "RIDER" && <LiveLocationMap />}

        {(verificationError || error) && <p className="auth-error" role="alert">{verificationError || error}</p>}
        {localPreview && (
          <button type="button" className="account-preview-button" onClick={onOpenPreview}>
            Open rider app preview
          </button>
        )}
        <form onSubmit={signOut}>
          <button className="account-signout-button" type="submit" disabled={busy}>
            {busy ? "Signing out…" : "Sign out"}
          </button>
        </form>
      </section>
    </main>
  );
}
