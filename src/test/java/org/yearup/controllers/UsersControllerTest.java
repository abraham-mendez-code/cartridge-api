package org.yearup.controllers;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.yearup.controllers.advice.GlobalExceptionHandler;
import org.yearup.data.UserDao;
import org.yearup.models.User;

import java.security.Principal;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Checks the rules of PUT /users/{id}/role. Who may call it (admins only) is
 * covered by ControllerSecurityTest, so these tests skip security and act as
 * the admin "admin".
 */
class UsersControllerTest
{
    private static final Principal ADMIN = () -> "admin";

    private UserDao userDao;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
    {
        userDao = mock(UserDao.class);
        when(userDao.getUserById(1)).thenReturn(new User(1, "user", "", "USER"));
        when(userDao.getUserById(2)).thenReturn(new User(2, "admin", "", "ADMIN"));
        when(userDao.getUserById(3)).thenReturn(new User(3, "otheradmin", "", "ADMIN"));

        mockMvc = MockMvcBuilders.standaloneSetup(new UsersController(userDao))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private ResultActions changeRole(int userId, String role) throws Exception
    {
        return mockMvc.perform(put("/users/" + userId + "/role").principal(ADMIN)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{ \"role\": \"" + role + "\" }"));
    }

    @Test
    public void promotingAUser_shouldSaveRoleAdmin() throws Exception
    {
        changeRole(1, "ADMIN").andExpect(status().isOk());
        verify(userDao).updateRole(1, "ROLE_ADMIN");
    }

    @Test
    public void roleNames_shouldBeAcceptedInAnyCase_andWithThePrefix() throws Exception
    {
        changeRole(1, "role_admin").andExpect(status().isOk());
        verify(userDao).updateRole(1, "ROLE_ADMIN");
    }

    @Test
    public void unknownRole_shouldBeRejected() throws Exception
    {
        changeRole(1, "SUPERUSER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Role must be USER or ADMIN."));
        verify(userDao, never()).updateRole(anyInt(), anyString());
    }

    @Test
    public void emptyRole_shouldBeRejected() throws Exception
    {
        changeRole(1, "").andExpect(status().isBadRequest());
        verify(userDao, never()).updateRole(anyInt(), anyString());
    }

    @Test
    public void missingUser_shouldReturn404() throws Exception
    {
        changeRole(99, "ADMIN")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("User not found."));
    }

    @Test
    public void changingYourOwnRole_shouldBeRejected() throws Exception
    {
        changeRole(2, "USER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You can't change your own role."));
        verify(userDao, never()).updateRole(anyInt(), anyString());
    }

    @Test
    public void demotingTheLastAdmin_shouldBeRejected() throws Exception
    {
        // only one admin is left in the database (for example, the caller's own
        // admin role was already removed but their old token still works)
        when(userDao.countByRole("ROLE_ADMIN")).thenReturn(1);

        changeRole(3, "USER")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("There must be at least one admin."));
        verify(userDao, never()).updateRole(anyInt(), anyString());
    }

    @Test
    public void demotingAnotherAdmin_shouldWork_whenAnotherAdminRemains() throws Exception
    {
        when(userDao.countByRole("ROLE_ADMIN")).thenReturn(2);

        changeRole(3, "USER").andExpect(status().isOk());
        verify(userDao).updateRole(3, "ROLE_USER");
    }
}
