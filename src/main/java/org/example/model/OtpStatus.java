package org.example.model;

public enum OtpStatus {
    /** Code is valid and may still be used. */
    ACTIVE,
    /** Code's time-to-live elapsed before it was used. */
    EXPIRED,
    /** Code passed validation and was consumed. */
    USED
}
