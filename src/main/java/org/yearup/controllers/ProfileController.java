package org.yearup.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.yearup.data.ProfileDao;
import org.yearup.data.UserDao;
import org.yearup.models.Profile;
import org.yearup.models.User;

import java.security.Principal;

@RestController
@RequestMapping("profile")
@CrossOrigin
@PreAuthorize("isAuthenticated()")
public class ProfileController {

    private final ProfileDao profileDao;
    private final UserDao userDao;

    @Autowired
    public ProfileController(ProfileDao profileDao, UserDao userDao)
    {
        this.profileDao = profileDao;
        this.userDao = userDao;
    }

    // Errors are not caught here. GlobalExceptionHandler turns any exception into a JSON error.

    @GetMapping("")
    public Profile getByUserId(Principal principal)
    {
        return profileDao.getByUserId(getUserId(principal));
    }

    @PutMapping("")
    public Profile update(@RequestBody Profile profile, Principal principal)
    {
        return profileDao.update(getUserId(principal), profile);
    }

    protected int getUserId(Principal principal)
    {
        User user = userDao.getByUserName(principal.getName());
        return user.getId();
    }
}
