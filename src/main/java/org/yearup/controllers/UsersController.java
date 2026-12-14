package org.yearup.controllers;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.data.UserDao;
import org.yearup.models.User;
import org.yearup.models.authentication.RoleChangeDto;

import javax.validation.Valid;
import java.security.Principal;
import java.util.Set;

/**
 * Lets an admin promote a user to admin or demote an admin to a regular user.
 * New accounts from /register are always regular users, so this is the only
 * way to make more admins. The first admin comes from the seed data.
 */
@RestController
@RequestMapping("users")
@CrossOrigin
@PreAuthorize("hasRole('ROLE_ADMIN')")
public class UsersController
{
    private static final Logger log = LoggerFactory.getLogger(UsersController.class);

    /** The only roles that can be assigned. Anything else is rejected. */
    private static final Set<String> ALLOWED_ROLES = Set.of("USER", "ADMIN");

    private final UserDao userDao;

    public UsersController(UserDao userDao)
    {
        this.userDao = userDao;
    }

    /**
     * Changes a user's role.
     *
     * <p>The change takes effect at that user's next login, because a JWT keeps
     * the role it was issued with (issue #47 makes old tokens stop working).
     *
     * @param id        the user to change
     * @param change    the new role, "USER" or "ADMIN"
     * @param principal the admin making the change
     * @return the user with the new role
     */
    @PutMapping("{id}/role")
    public User changeRole(@PathVariable int id, @Valid @RequestBody RoleChangeDto change, Principal principal)
    {
        // 1. Only accept roles we know. "admin", "ADMIN" and "ROLE_ADMIN" all mean ADMIN.
        String role = change.getRole().trim().toUpperCase();
        if (role.startsWith("ROLE_"))
        {
            role = role.substring("ROLE_".length());
        }
        if (!ALLOWED_ROLES.contains(role))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Role must be USER or ADMIN.");
        }
        String newRole = "ROLE_" + role;

        // 2. The user has to exist.
        User target = userDao.getUserById(id);
        if (target == null)
        {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found.");
        }

        // 3. Admins can't change their own role, so nobody demotes themselves by accident.
        if (target.getUsername().equalsIgnoreCase(principal.getName()))
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't change your own role.");
        }

        // Nothing to do if the role is already the same.
        String oldRole = target.getRole();
        if (oldRole.equals(newRole))
        {
            return target;
        }

        // 4. Never demote the last admin. Step 3 normally prevents this already; this is
        //    a second line of defense, for example if the caller's own admin role was
        //    removed but their old token still works.
        if (oldRole.equals("ROLE_ADMIN") && userDao.countByRole("ROLE_ADMIN") <= 1)
        {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "There must be at least one admin.");
        }

        userDao.updateRole(id, newRole);
        log.info("{} changed the role of user {} ({}) from {} to {}",
                principal.getName(), id, target.getUsername(), oldRole, newRole);

        return userDao.getUserById(id);
    }
}
