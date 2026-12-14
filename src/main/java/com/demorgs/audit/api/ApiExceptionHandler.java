package com.demorgs.audit.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class ApiExceptionHandler {

	@ExceptionHandler(AuditNotFoundException.class)
	@ResponseStatus(HttpStatus.NOT_FOUND)
	ApiError notFound(AuditNotFoundException exception) {
		return new ApiError("AUDIT_NOT_FOUND", exception.getMessage());
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	@ResponseStatus(HttpStatus.BAD_REQUEST)
	ApiError invalidParameter(MethodArgumentTypeMismatchException exception) {
		return new ApiError("INVALID_PARAMETER", "Invalid value for " + exception.getName());
	}

}
