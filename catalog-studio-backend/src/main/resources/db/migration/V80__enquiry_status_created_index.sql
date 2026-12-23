-- Speed the default NEW enquiry inbox: status filter + newest first.
CREATE INDEX IF NOT EXISTS idx_enquiries_status_created
    ON enquiries (status, created_at DESC);
