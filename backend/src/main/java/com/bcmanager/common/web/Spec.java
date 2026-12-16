package com.bcmanager.common.web;

import com.bcmanager.common.util.TextUtils;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;

/** Small helpers shared by the Specification based searches. */
public final class Spec {

    private Spec() {
    }

    /** Case-insensitive "contains" match that treats the typed text literally. */
    public static Predicate containsIgnoreCase(CriteriaBuilder cb, Expression<String> field, String text) {
        return cb.like(cb.lower(field), "%" + TextUtils.escapeLike(text.toLowerCase()) + "%", '\\');
    }
}
