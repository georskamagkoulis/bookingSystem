package gr.skam.booking.controller;

import gr.skam.booking.dto.LoginRequest;
import gr.skam.booking.dto.LoginResponse;
import gr.skam.booking.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Owner login: trades an email and password for a token. */
@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * Logs an owner in.
     *
     * @param request the email and password; checked by Bean Validation first
     * @return the token, with status 200; a failed login answers 401
     */
    @PostMapping("/login")
    LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
