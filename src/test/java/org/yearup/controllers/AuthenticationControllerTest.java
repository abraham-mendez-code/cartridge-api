package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yearup.data.ProfileDao;
import org.yearup.data.UserDao;
import org.yearup.models.User;
import org.yearup.security.jwt.TokenProvider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests the /register endpoint without a database. The DAOs are Mockito
 * fakes, so each test can check exactly what the controller tried to save.
 */
class AuthenticationControllerTest
{
    private UserDao userDao;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        userDao = mock(UserDao.class);
        ProfileDao profileDao = mock(ProfileDao.class);

        // the username is free, and create() hands back the user it was given with a new id
        when(userDao.exists(anyString())).thenReturn(false);
        when(userDao.create(any(User.class))).thenAnswer(call -> {
            User user = call.getArgument(0);
            user.setId(99);
            return user;
        });

        AuthenticationController controller = new AuthenticationController(
                mock(TokenProvider.class), mock(AuthenticationManagerBuilder.class), userDao, profileDao);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    public void register_shouldCreateRegularUser_evenWhenAdminRoleIsSent() throws Exception
    {
        // arrange: a client trying to make itself an admin
        String body = """
                {
                  "username": "sneaky",
                  "password": "secret123",
                  "confirmPassword": "secret123",
                  "role": "ADMIN"
                }
                """;

        // act
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // assert: the user the controller saved is a regular user
        assertEquals("ROLE_USER", savedUser().getRole());
    }

    @Test
    public void register_shouldCreateRegularUser_whenNoRoleIsSent() throws Exception
    {
        // arrange
        String body = """
                {
                  "username": "newcustomer",
                  "password": "secret123",
                  "confirmPassword": "secret123"
                }
                """;

        // act
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());

        // assert
        assertEquals("ROLE_USER", savedUser().getRole());
    }

    @Test
    public void register_shouldReturnBadRequest_andCreateNoUser_whenPasswordsDoNotMatch() throws Exception
    {
        // arrange
        String body = """
                {
                  "username": "newcustomer",
                  "password": "secret123",
                  "confirmPassword": "secret124"
                }
                """;

        // act and assert
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("Passwords do not match."));
        verify(userDao, never()).create(any(User.class));
    }

    @Test
    public void register_shouldReturnBadRequest_andCreateNoUser_whenUsernameIsTaken() throws Exception
    {
        // arrange
        when(userDao.exists("user")).thenReturn(true);
        String body = """
                {
                  "username": "user",
                  "password": "secret123",
                  "confirmPassword": "secret123"
                }
                """;

        // act and assert
        mockMvc.perform(post("/register").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(status().reason("That username is not available."));
        verify(userDao, never()).create(any(User.class));
    }

    private User savedUser()
    {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userDao).create(captor.capture());
        return captor.getValue();
    }
}
