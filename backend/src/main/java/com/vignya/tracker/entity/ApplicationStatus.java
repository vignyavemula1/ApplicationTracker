package com.vignya.tracker.entity;

/** The stages of a job application, in pipeline order. */
public enum ApplicationStatus {
    TODO,
    APPLIED,
    TEST,
    INTERVIEW,
    OFFER,
    REJECTED,
    NO_REPLY
}
