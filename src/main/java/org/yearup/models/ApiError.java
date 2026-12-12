package org.yearup.models;

/**
 * The JSON body every error response uses, so the frontend always gets the same shape:
 *
 * <pre>
 * {
 *   "timestamp": "2026-12-12T06:50:00Z",
 *   "status": 400,
 *   "error": "Bad Request",
 *   "message": "That username is not available.",
 *   "path": "/register"
 * }
 * </pre>
 *
 * @param timestamp when the error happened, in ISO 8601 (UTC)
 * @param status    the HTTP status code
 * @param error     the standard name of that status, such as "Bad Request"
 * @param message   what went wrong, safe to show to a user
 * @param path      the request path that failed
 */
public record ApiError(String timestamp, int status, String error, String message, String path)
{
}
