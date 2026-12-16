package com.bcmanager.exports;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MonthExportRepository extends JpaRepository<MonthExport, Long> {

    Optional<MonthExport> findByCollectionId(Long collectionId);

    @Query("select e from MonthExport e join fetch e.collection c where c.bcGroup.id = :groupId order by c.monthStart asc")
    List<MonthExport> findForGroup(@Param("groupId") Long groupId);

    /** Locked months that have no Excel file yet (for example months locked before this feature existed). */
    @Query("select c.id from MonthlyCollection c where c.status = com.bcmanager.collection.CollectionStatus.LOCKED "
            + "and not exists (select e.id from MonthExport e where e.collection = c) order by c.monthStart asc")
    List<Long> findLockedCollectionIdsWithoutExport();
}
