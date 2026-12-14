package com.est.grademanagement.security;

import org.springframework.security.core.context.SecurityContextHolder;

public final class InternalIdentifiers {
    private InternalIdentifiers() {}

    public static boolean visibleToCurrentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }

    public static String attachment(String publicFilename, String adminFilename) {
        String filename = visibleToCurrentUser() ? adminFilename : publicFilename;
        return "attachment; filename=\"" + filename + "\"";
    }
}
