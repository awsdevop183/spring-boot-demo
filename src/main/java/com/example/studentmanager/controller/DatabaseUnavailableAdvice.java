package com.example.studentmanager.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * The app is expected to run even before the database container is up (see
 * DatabaseSchemaInitializer). Without this, any page that touches the
 * database would throw a raw 500 in that window instead of the frontend
 * still rendering.
 *
 * Two exception types, not one: a query that fails mid-execution surfaces
 * as DataAccessException, but Spring Data's @Transactional opens a
 * connection *before* running the query - if that fails, it throws
 * CannotCreateTransactionException instead, which is in the separate
 * TransactionException hierarchy.
 */
@ControllerAdvice
public class DatabaseUnavailableAdvice {

    private static final Logger log = LoggerFactory.getLogger(DatabaseUnavailableAdvice.class);

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public String handleDatabaseUnavailable(Exception ex) {
        log.warn("Page requested while the database isn't reachable yet: {}", ex.getMessage());
        return "database-unavailable";
    }
}
