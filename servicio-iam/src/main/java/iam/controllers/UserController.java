package iam.controllers;

import iam.dtos.AuthDtos.UserDTO;
import iam.dtos.UserDtos.CreateSupervisorRequest;
import iam.exceptions.AuthException;
import iam.services.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/supervisores")
    public ResponseEntity<List<UserDTO>> getSupervisores() {
        return ResponseEntity.ok(userService.listarSupervisores());
    }

    @PostMapping("/supervisores")
    public ResponseEntity<UserDTO> createSupervisor(@RequestBody CreateSupervisorRequest request) {
        return ResponseEntity.ok(userService.crearSupervisor(request));
    }

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<String> handleAuthException(AuthException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ex.getMessage());
    }
}