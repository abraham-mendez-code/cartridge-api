package org.yearup.data;

/**
 * Thrown when a user tries to check out with nothing in their cart.
 */
public class EmptyCartException extends RuntimeException
{
    public EmptyCartException(int userId)
    {
        super("User " + userId + " tried to check out with an empty cart.");
    }
}
