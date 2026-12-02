package com.lawagent.document;

public enum LegalTemplateType {
    CIVIL_COMPLAINT("民事起诉状"),
    CIVIL_DEFENSE("民事答辩状"),
    EVIDENCE_INDEX("证据目录"),
    LEGAL_OPINION("法律意见摘要"),
    NOTICE_LETTER("通知函");

    private final String displayName;

    LegalTemplateType(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
