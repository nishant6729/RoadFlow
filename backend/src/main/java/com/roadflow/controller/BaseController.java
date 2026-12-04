package com.roadflow.controller;

import com.roadflow.model.User;
import com.roadflow.service.AuthService;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Shared helper: resolve the authenticated domain user from the security context. */
public abstract class BaseController {

    protected final AuthService authService;

    protected BaseController(AuthService authService) {
        this.authService = authService;
    }

    protected User currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new com.roadflow.exception.ApiException(
                    org.springframework.http.HttpStatus.UNAUTHORIZED, "Not authenticated");
        }
        return authService.findByEmail(auth.getName());
    }
}
