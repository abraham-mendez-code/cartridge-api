package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.yearup.models.User;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class MySqlUserDaoTest extends BaseDaoTestClass
{
    // test-data.sql seeds "user" (id 1, ROLE_USER) and "admin" (id 2, ROLE_ADMIN)
    private MySqlUserDao dao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlUserDao(dataSource);
    }

    // getByUserName

    @Test
    public void getByUserName_shouldReturn_theSeededUser()
    {
        // act
        User actual = dao.getByUserName("user");

        // assert
        assertNotNull(actual, "The seeded user \"user\" should be found.");
        assertAll("fields should match test-data.sql",
                () -> assertEquals(1, actual.getId()),
                () -> assertEquals("user", actual.getUsername()),
                () -> assertEquals("ROLE_USER", actual.getRole())
        );
    }

    @Test
    public void getByUserName_shouldReturnNull_whenUserDoesNotExist()
    {
        assertNull(dao.getByUserName("nobody"));
    }

    // exists

    @Test
    public void exists_shouldBeTrue_forSeededUser_andFalse_forUnknownName()
    {
        assertAll(
                () -> assertTrue(dao.exists("admin")),
                () -> assertFalse(dao.exists("nobody"))
        );
    }

    // create

    @Test
    public void create_shouldSaveUser_withHashedPassword()
    {
        // arrange
        User newUser = new User();
        newUser.setUsername("newcustomer");
        newUser.setPassword("secret123");
        newUser.addRole("USER");

        // act
        User created = dao.create(newUser);

        // assert: what create() returns
        assertNotNull(created, "create() should return the saved user.");
        assertAll("returned user",
                () -> assertTrue(created.getId() > 0, "A new id should be generated."),
                () -> assertEquals("newcustomer", created.getUsername()),
                () -> assertEquals("ROLE_USER", created.getRole()),
                () -> assertEquals("", created.getPassword(), "The returned user should not carry the password hash.")
        );

        // assert: what is stored in the database
        User stored = dao.getByUserName("newcustomer");
        assertAll("stored password",
                () -> assertNotEquals("secret123", stored.getPassword(), "The plain password must never be stored."),
                () -> assertTrue(new BCryptPasswordEncoder().matches("secret123", stored.getPassword()),
                        "The stored hash should match the original password.")
        );
    }

    // updateRole and countByRole

    @Test
    public void countByRole_shouldCountTheSeededUsers()
    {
        // test-data.sql seeds one regular user and one admin
        assertAll(
                () -> assertEquals(1, dao.countByRole("ROLE_USER")),
                () -> assertEquals(1, dao.countByRole("ROLE_ADMIN"))
        );
    }

    @Test
    public void updateRole_shouldChangeOnlyThatUsersRole()
    {
        // act: promote the seeded regular user (id 1)
        dao.updateRole(1, "ROLE_ADMIN");

        // assert
        assertAll("user 1 is now an admin and the counts moved",
                () -> assertEquals("ROLE_ADMIN", dao.getUserById(1).getRole()),
                () -> assertEquals(2, dao.countByRole("ROLE_ADMIN")),
                () -> assertEquals(0, dao.countByRole("ROLE_USER"))
        );
    }
}
