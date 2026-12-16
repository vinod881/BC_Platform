package com.bcmanager.group;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface GroupRepository extends JpaRepository<BcGroup, Long>, JpaSpecificationExecutor<BcGroup> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<BcGroup> findByStatusOrderByNameAsc(GroupStatus status);

    List<BcGroup> findByStatusNotOrderByNameAsc(GroupStatus status);

    long countByStatus(GroupStatus status);
}
