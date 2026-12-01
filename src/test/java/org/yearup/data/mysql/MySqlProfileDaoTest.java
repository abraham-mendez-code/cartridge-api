package org.yearup.data.mysql;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.yearup.models.Profile;
import org.yearup.models.User;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

@SpringBootTest
class MySqlProfileDaoTest extends BaseDaoTestClass
{
    // test-data.sql seeds a profile for user 1 (Joe Joesephus) and user 2 (Adam Admamson)
    private MySqlProfileDao dao;
    private MySqlUserDao userDao;

    @BeforeEach
    public void setup()
    {
        dao = new MySqlProfileDao(dataSource);
        userDao = new MySqlUserDao(dataSource);
    }

    // getByUserId

    @Test
    public void getByUserId_shouldReturn_theSeededProfile()
    {
        // act
        Profile actual = dao.getByUserId(1);

        // assert
        assertNotNull(actual, "User 1 has a profile in test-data.sql.");
        assertAll("every field should match test-data.sql",
                () -> assertEquals(1, actual.getUserId()),
                () -> assertEquals("Joe", actual.getFirstName()),
                () -> assertEquals("Joesephus", actual.getLastName()),
                () -> assertEquals("800-555-1234", actual.getPhone()),
                () -> assertEquals("joejoesephus@email.com", actual.getEmail()),
                () -> assertEquals("789 Oak Avenue", actual.getAddress()),
                () -> assertEquals("Dallas", actual.getCity()),
                () -> assertEquals("TX", actual.getState()),
                () -> assertEquals("75051", actual.getZip())
        );
    }

    @Test
    public void getByUserId_shouldReturnNull_whenNoProfileExists()
    {
        assertNull(dao.getByUserId(999999));
    }

    // create

    @Test
    public void create_shouldSaveProfile_forANewUser()
    {
        // arrange: a profile needs a real user because of the foreign key
        User user = new User();
        user.setUsername("profiletester");
        user.setPassword("secret123");
        user.addRole("USER");
        int userId = userDao.create(user).getId();

        Profile profile = new Profile(userId, "Ana", "Lopez", "718-555-0000",
                "ana@email.com", "1 Main St", "Brooklyn", "NY", "11237");

        // act
        dao.create(profile);

        // assert
        Profile stored = dao.getByUserId(userId);
        assertNotNull(stored, "The new profile should be readable after create().");
        assertAll("stored profile",
                () -> assertEquals("Ana", stored.getFirstName()),
                () -> assertEquals("Brooklyn", stored.getCity()),
                () -> assertEquals("11237", stored.getZip())
        );
    }

    // update

    @Test
    public void update_shouldChangeGivenFields_andKeepBlankOnes()
    {
        // arrange: only the city is filled in, every other field is blank
        Profile changes = new Profile();
        changes.setCity("Houston");

        // act
        Profile updated = dao.update(1, changes);

        // assert
        assertAll("city changes, everything else stays as seeded",
                () -> assertEquals("Houston", updated.getCity()),
                () -> assertEquals("Joe", updated.getFirstName()),
                () -> assertEquals("joejoesephus@email.com", updated.getEmail()),
                () -> assertEquals("75051", updated.getZip())
        );
    }
}
