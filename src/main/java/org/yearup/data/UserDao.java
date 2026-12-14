package org.yearup.data;

import org.yearup.models.User;

import java.util.List;

public interface UserDao {

    List<User> getAll();

    User getUserById(int userId);

    User getByUserName(String username);

    int getIdByUsername(String username);

    User create(User user);

    boolean exists(String username);

    /**
     * Changes a user's role.
     *
     * @param userId the user to change
     * @param role   the full role name as stored, such as "ROLE_ADMIN"
     */
    void updateRole(int userId, String role);

    /**
     * Counts the users that have a role, for example to make sure at least one admin is left.
     *
     * @param role the full role name as stored, such as "ROLE_ADMIN"
     * @return how many users have that role
     */
    int countByRole(String role);
}
