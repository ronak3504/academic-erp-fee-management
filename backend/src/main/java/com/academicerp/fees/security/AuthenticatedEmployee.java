package com.academicerp.fees.security;

/** Principal stored in the security context for the current request. */
public record AuthenticatedEmployee(Integer id, String email, String department) { }
