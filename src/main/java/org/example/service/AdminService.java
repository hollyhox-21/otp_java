package org.example.service;

import org.example.dao.OtpConfigDao;
import org.example.dao.UserDao;
import org.example.model.OtpConfig;
import org.example.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/** Administrator-only business logic: OTP config, user listing and deletion. */
public class AdminService {

    private static final Logger log = LoggerFactory.getLogger(AdminService.class);

    private static final int MIN_CODE_LENGTH = 4;
    private static final int MAX_CODE_LENGTH = 10;

    private final OtpConfigDao otpConfigDao;
    private final UserDao userDao;

    public AdminService(OtpConfigDao otpConfigDao, UserDao userDao) {
        this.otpConfigDao = otpConfigDao;
        this.userDao = userDao;
    }

    public OtpConfig getConfig() {
        return otpConfigDao.get();
    }

    public OtpConfig updateConfig(int codeLength, int ttlSeconds) {
        if (codeLength < MIN_CODE_LENGTH || codeLength > MAX_CODE_LENGTH) {
            throw ApiException.badRequest(
                    "codeLength must be between " + MIN_CODE_LENGTH + " and " + MAX_CODE_LENGTH);
        }
        if (ttlSeconds <= 0) {
            throw ApiException.badRequest("ttlSeconds must be positive");
        }
        otpConfigDao.update(codeLength, ttlSeconds);
        log.info("OTP config updated: codeLength={}, ttlSeconds={}", codeLength, ttlSeconds);
        return new OtpConfig(codeLength, ttlSeconds);
    }

    /** All users except administrators. */
    public List<User> listNonAdminUsers() {
        return userDao.findAllNonAdmins();
    }

    /** Deletes a user and (via cascade) all their OTP codes. */
    public void deleteUser(long userId) {
        User target = userDao.findById(userId)
                .orElseThrow(() -> ApiException.notFound("User not found"));
        // Guard: admins are not listed and must not be deletable through this API.
        if (target.getRole() == org.example.model.Role.ADMIN) {
            throw ApiException.forbidden("Administrators cannot be deleted");
        }
        userDao.deleteById(userId);
        log.info("Deleted user id={} (login='{}') and attached OTP codes", userId, target.getLogin());
    }
}
