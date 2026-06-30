package org.example.service;

import org.example.dao.UserDao;
import org.example.model.Role;
import org.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Registration and login business logic. */
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UserDao userDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserDao userDao, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userDao = userDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    /**
     * Registers a new user. Only one ADMIN may ever exist — a second admin
     * registration is rejected with 409.
     */
    public User register(String login, String password, Role role) {
        validateCredentials(login, password);

        if (userDao.existsByLogin(login)) {
            throw ApiException.conflict("Login already taken");
        }
        if (role == Role.ADMIN && userDao.adminExists()) {
            throw ApiException.conflict("An administrator already exists");
        }

        String hash = passwordEncoder.hash(password);
        User user = userDao.insert(login, hash, role);
        log.info("Registered user '{}' with role {}", login, role);
        return user;
    }

    /** Authenticates and returns a signed JWT. */
    public String login(String login, String password) {
        User user = userDao.findByLogin(login)
                .orElseThrow(() -> ApiException.unauthorized("Invalid login or password"));
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            throw ApiException.unauthorized("Invalid login or password");
        }
        log.info("User '{}' logged in", login);
        return jwtService.issue(user.getId(), user.getLogin(), user.getRole());
    }

    private void validateCredentials(String login, String password) {
        if (login == null || login.isBlank()) {
            throw ApiException.badRequest("login is required");
        }
        if (password == null || password.length() < 4) {
            throw ApiException.badRequest("password must be at least 4 characters");
        }
    }
}
