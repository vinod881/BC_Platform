package com.bcmanager.messaging;

/** Puts the person's own name at the top of a message whose template does not already use {MemberName}. */
final class Greeting {

    private Greeting() {
    }

    static String apply(String language, String templateBody, String renderedBody, String memberName) {
        if (memberName == null || memberName.isBlank() || (templateBody != null && templateBody.contains("{MemberName}"))) {
            return renderedBody;
        }
        return hello(language) + " " + memberName.trim() + ",\n\n" + renderedBody;
    }

    private static String hello(String language) {
        if ("KN".equalsIgnoreCase(language)) {
            return "\u0CA8\u0CAE\u0CB8\u0CCD\u0C95\u0CBE\u0CB0"; // Kannada
        }
        if ("MR".equalsIgnoreCase(language)) {
            return "\u0928\u092E\u0938\u094D\u0915\u093E\u0930"; // Marathi
        }
        return "Hello";
    }
}
