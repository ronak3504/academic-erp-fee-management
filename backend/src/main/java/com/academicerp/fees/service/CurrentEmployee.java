package com.academicerp.fees.service;

import com.academicerp.fees.exception.ApiException;
import com.academicerp.fees.security.AuthenticatedEmployee;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

final class CurrentEmployee {
    private CurrentEmployee() { }

    static Integer id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedEmployee e) {
            return e.id();
        }
        throw new ApiException(HttpStatus.UNAUTHORIZED, "Authentication required. Please log in.");
    }
}
