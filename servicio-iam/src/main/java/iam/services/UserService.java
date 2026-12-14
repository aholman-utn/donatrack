package iam.services;

import iam.domain.User;
import iam.dtos.AuthDtos.UserDTO;
import iam.dtos.UserDtos.CreateSupervisorRequest;
import iam.enums.AuthProvider;
import iam.enums.Role;
import iam.exceptions.AuthException;
import iam.repositories.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class UserService {

    private final UserRepository userRepository;

    public UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public List<UserDTO> listarSupervisores() {
        return userRepository.findByRole(Role.SUPERVISOR).stream()
                .map(this::toUserDTO)
                .toList();
    }

    public UserDTO crearSupervisor(CreateSupervisorRequest request) {
        if (request == null || request.email() == null || request.email().trim().isEmpty()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "El email es obligatorio");
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);

        if (userRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new AuthException(HttpStatus.BAD_REQUEST, "El usuario ya se encuentra registrado");
        }

        User newSupervisor = User.builder()
                .email(email)
                .role(Role.SUPERVISOR)
                .provider(AuthProvider.GOOGLE)
                .build();

        User saved = userRepository.save(newSupervisor);
        return toUserDTO(saved);
    }

    private UserDTO toUserDTO(User user) {
        return new UserDTO(
                user.getId(),
                user.getEmail(),
                user.getRole().name(),
                user.getName(),
                user.getPicture()
        );
    }
}