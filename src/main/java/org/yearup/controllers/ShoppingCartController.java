package org.yearup.controllers;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.yearup.data.ProductDao;
import org.yearup.data.ShoppingCartDao;
import org.yearup.data.UserDao;
import org.yearup.models.Product;
import org.yearup.models.ShoppingCart;
import org.yearup.models.ShoppingCartItem;
import org.yearup.models.User;

import java.security.Principal;

@RestController
@RequestMapping("cart")
@CrossOrigin
@PreAuthorize("isAuthenticated()")
public class ShoppingCartController
{
    private final ShoppingCartDao shoppingCartDao;
    private final UserDao userDao;

    @Autowired
    public ShoppingCartController(ShoppingCartDao shoppingCartDao, UserDao userDao, ProductDao productDao) {
        this.shoppingCartDao = shoppingCartDao;
        this.userDao = userDao;
    }

    // Errors are not caught here. GlobalExceptionHandler turns any exception into a JSON error.

    @GetMapping("")
    public ShoppingCart getCart(Principal principal)
    {
        return shoppingCartDao.getByUserId(getUserId(principal));
    }

    @PostMapping("products/{productId}")
    public void addToCart(@PathVariable int productId, Principal principal)
    {
        shoppingCartDao.addItem(getUserId(principal), productId);
    }

    @PutMapping("products/{productId}")
    public void updateCart(@PathVariable int productId, @RequestBody ShoppingCartItem item, Principal principal)
    {
        int quantity = item.getQuantity();
        if (quantity < 0)
        {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Quantity cannot be negative.");
        }
        shoppingCartDao.updateItem(getUserId(principal), productId, quantity);
    }

    @DeleteMapping("")
    public void clearCart(Principal principal)
    {
        shoppingCartDao.clearCart(getUserId(principal));
    }

    protected int getUserId(Principal principal)
    {
        User user = userDao.getByUserName(principal.getName());
        return user.getId();
    }
}
