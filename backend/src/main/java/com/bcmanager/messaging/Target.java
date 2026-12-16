package com.bcmanager.messaging;

import java.util.Map;

/**
 * One person to message, with the placeholder values for that person. {@code dedupeBase} identifies the event
 * (for example "DUE_REMINDER:c12:m45"); with the channel appended it makes sure the same message is never queued twice.
 * When {@code customSubject}/{@code customBody} are set they are used instead of a stored template.
 */
public record Target(Long memberId, String name, String phone, String email, String language, Long groupId,
                     String groupName, Long collectionId, Long campaignId, Map<String, String> values, String dedupeBase,
                     String customSubject, String customBody) {

    public Target withText(String subject, String body) {
        return new Target(memberId, name, phone, email, language, groupId, groupName, collectionId, campaignId, values,
                dedupeBase, subject, body);
    }
}
