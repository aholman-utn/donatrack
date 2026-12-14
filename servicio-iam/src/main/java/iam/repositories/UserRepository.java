package iam.repositories;

import iam.domain.User;
import iam.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    List<User> findByRole(Role role);

    @Modifying(clearAutomatically = true)
    @Transactional
    @Query("update User u set u.password = :password where lower(u.email) = lower(:email) and u.role = :role and u.password is null")
    int activar(@Param("email") String email, @Param("role") Role role, @Param("password") String password);
}