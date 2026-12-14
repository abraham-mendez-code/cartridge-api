package org.yearup.models.authentication;

import javax.validation.constraints.NotEmpty;

/**
 * The body of PUT /users/{id}/role, for example { "role": "ADMIN" }.
 */
public class RoleChangeDto
{
    @NotEmpty(message = "Role is required.")
    private String role;

    public String getRole()
    {
        return role;
    }

    public void setRole(String role)
    {
        this.role = role;
    }
}
