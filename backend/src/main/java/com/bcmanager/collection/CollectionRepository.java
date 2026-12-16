package com.bcmanager.collection;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CollectionRepository extends JpaRepository<MonthlyCollection, Long> {

    List<MonthlyCollection> findByBcGroupIdOrderByMonthStartAsc(Long groupId);

    Optional<MonthlyCollection> findByBcGroupIdAndMonthStart(Long groupId, LocalDate monthStart);

    boolean existsByBcGroupIdAndMonthStart(Long groupId, LocalDate monthStart);

    long countByBcGroupId(Long groupId);

    Optional<MonthlyCollection> findFirstByBcGroupIdOrderByMonthStartDesc(Long groupId);

    @Query("select c from MonthlyCollection c join fetch c.bcGroup g where c.bcDate = :date and g.status = com.bcmanager.group.GroupStatus.ACTIVE")
    List<MonthlyCollection> findByBcDateInActiveGroups(@Param("date") LocalDate date);

    @Query("select c from MonthlyCollection c join fetch c.bcGroup where c.id = :id")
    Optional<MonthlyCollection> findDetailedById(@Param("id") Long id);

    @Query("select c from MonthlyCollection c where c.status = com.bcmanager.collection.CollectionStatus.OPEN "
            + "and c.manuallyUnlocked = false and c.monthStart < :currentMonth")
    List<MonthlyCollection> findLockable(@Param("currentMonth") LocalDate currentMonth);

    @Query("select c from MonthlyCollection c where c.bcGroup.id = :groupId and c.monthStart >= :from "
            + "and c.status = com.bcmanager.collection.CollectionStatus.OPEN")
    List<MonthlyCollection> findOpenFrom(@Param("groupId") Long groupId, @Param("from") LocalDate from);

    @Query("select c from MonthlyCollection c where c.bcGroup.id = :groupId "
            + "and c.status = com.bcmanager.collection.CollectionStatus.OPEN")
    List<MonthlyCollection> findOpenForGroup(@Param("groupId") Long groupId);

    @Query("select c from MonthlyCollection c join fetch c.bcGroup g "
            + "where g.status = com.bcmanager.group.GroupStatus.ACTIVE and c.monthStart between :from and :to")
    List<MonthlyCollection> findForActiveGroupsBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select c from MonthlyCollection c join fetch c.bcGroup g "
            + "where g.status = com.bcmanager.group.GroupStatus.ACTIVE and c.bcDate >= :today order by c.bcDate asc")
    List<MonthlyCollection> findUpcomingForActiveGroups(@Param("today") LocalDate today);
}
