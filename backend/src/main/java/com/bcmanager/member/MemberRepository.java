package com.bcmanager.member;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long>, JpaSpecificationExecutor<Member> {

    List<Member> findByBcGroupIdOrderBySeatNoAsc(Long groupId);

    List<Member> findByBcGroupIdAndStatusOrderBySeatNoAsc(Long groupId, MemberStatus status);

    long countByBcGroupId(Long groupId);

    long countByBcGroupIdAndStatus(Long groupId, MemberStatus status);

    long countByStatus(MemberStatus status);

    long countByStatusAndBcGroupStatus(MemberStatus status, com.bcmanager.group.GroupStatus groupStatus);

    @Query("select m.bcGroup.id, count(m) from Member m group by m.bcGroup.id")
    List<Object[]> countsPerGroup();

    @Query("select m from Member m join fetch m.bcGroup g where g.id in :groupIds and m.status = com.bcmanager.member.MemberStatus.ACTIVE order by g.id, m.seatNo")
    List<Member> findActiveInGroups(@Param("groupIds") java.util.Collection<Long> groupIds);

    @Query("select m from Member m join fetch m.bcGroup g where g.status = com.bcmanager.group.GroupStatus.ACTIVE and m.status = com.bcmanager.member.MemberStatus.ACTIVE order by g.id, m.seatNo")
    List<Member> findAllActiveInActiveGroups();

    @Query("select m from Member m join fetch m.bcGroup where m.id in :ids and m.status = com.bcmanager.member.MemberStatus.ACTIVE")
    List<Member> findActiveByIds(@Param("ids") java.util.Collection<Long> ids);

    @Query("select max(m.seatNo) from Member m where m.bcGroup.id = :groupId")
    Integer maxSeatNo(@Param("groupId") Long groupId);

    @Query("select m.seatNo from Member m where m.bcGroup.id = :groupId")
    List<Integer> seatNumbers(@Param("groupId") Long groupId);

    @Query("select m from Member m join fetch m.bcGroup where m.id = :id")
    java.util.Optional<Member> findDetailedById(@Param("id") Long id);
}
