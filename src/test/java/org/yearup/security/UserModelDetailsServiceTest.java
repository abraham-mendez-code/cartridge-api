package org.yearup.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.yearup.data.UserDao;
import org.yearup.models.User;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Checks that login treats an unknown username exactly like a wrong password,
 * so a failed login never reveals which usernames exist.
 */
class UserModelDetailsServiceTest
{
    private UserModelDetailsService service;
    private DaoAuthenticationProvider provider;

    @BeforeEach
    public void setup()
    {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
        UserDao userDao = mock(UserDao.class);
        when(userDao.getByUserName("user")).thenReturn(new User(1, "user", encoder.encode("password"), "USER"));

        service = new UserModelDetailsService(userDao);

        // the same login check Spring Security runs for POST /login
        provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(service);
        provider.setPasswordEncoder(encoder);
    }

    @Test
    public void loadUserByUsername_shouldFindAKnownUser()
    {
        UserDetails details = service.loadUserByUsername("user");
        assertEquals("user", details.getUsername());
    }

    @Test
    public void loadUserByUsername_shouldThrowUsernameNotFound_notNullPointer()
    {
        // before the fix this threw a NullPointerException
        assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("nobody"));
    }

    @Test
    public void unknownUsername_andWrongPassword_shouldFailTheSameWay()
    {
        AuthenticationException wrongPassword = assertThrows(AuthenticationException.class,
                () -> provider.authenticate(new UsernamePasswordAuthenticationToken("user", "wrong")));
        AuthenticationException unknownUser = assertThrows(AuthenticationException.class,
                () -> provider.authenticate(new UsernamePasswordAuthenticationToken("nobody", "wrong")));

        assertAll("both failures look identical",
                () -> assertTrue(wrongPassword instanceof BadCredentialsException),
                () -> assertEquals(wrongPassword.getClass(), unknownUser.getClass()),
                () -> assertEquals(wrongPassword.getMessage(), unknownUser.getMessage())
        );
    }
}
