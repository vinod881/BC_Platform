package com.bcmanager.admin;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminRepository extends JpaRepository<Admin, Long> {

    Optional<Admin> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    List<Admin> findAllByOrderByFullNameAsc();

    List<Admin> findByEnabledTrueOrderByFullNameAsc();

    long countByRoleAndEnabledTrue(AdminRole role);
}
