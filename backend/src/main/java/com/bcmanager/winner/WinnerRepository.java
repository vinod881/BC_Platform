package com.bcmanager.winner;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WinnerRepository extends JpaRepository<Winner, Long> {

    boolean existsByBcGroupIdAndMemberId(Long groupId, Long memberId);

    boolean existsByMemberId(Long memberId);

    @EntityGraph(attributePaths = {"member", "collection", "selectedBy"})
    Optional<Winner> findByCollectionId(Long collectionId);

    @EntityGraph(attributePaths = {"member", "collection", "selectedBy"})
    List<Winner> findByBcGroupIdOrderByCollectionMonthStartAsc(Long groupId);

    long countByBcGroupId(Long groupId);

    @Query("select w.member.id from Winner w where w.bcGroup.id = :groupId")
    List<Long> memberIdsForGroup(@Param("groupId") Long groupId);

    @org.springframework.data.jpa.repository.Query("select w from Winner w join fetch w.member join fetch w.bcGroup g join fetch w.collection c "
            + "where c.monthStart = :month order by g.name")
    java.util.List<Winner> findForMonth(@org.springframework.data.repository.query.Param("month") java.time.LocalDate month);

    @Query("select w from Winner w join fetch w.member join fetch w.bcGroup join fetch w.collection where w.id = :id")
    Optional<Winner> findWithDetails(@Param("id") Long id);
}
