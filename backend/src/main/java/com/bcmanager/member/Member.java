package com.bcmanager.member;

import com.bcmanager.common.persistence.AuditedEntity;
import com.bcmanager.group.BcGroup;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "members")
public class Member extends AuditedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private BcGroup bcGroup;

    private int seatNo;

    private String name;

    private String phone;

    private String email;

    private String language;

    private String details;

    private BigDecimal monthlyAmount;

    private LocalDate joiningDate;

    @Enumerated(EnumType.STRING)
    private MemberStatus status;

    @Version
    private long version;

    public Member() {
    }

    public BcGroup getBcGroup() {
        return bcGroup;
    }

    public void setBcGroup(BcGroup bcGroup) {
        this.bcGroup = bcGroup;
    }

    public int getSeatNo() {
        return seatNo;
    }

    public void setSeatNo(int seatNo) {
        this.seatNo = seatNo;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getLanguage() {
        return language;
    }

    public void setLanguage(String language) {
        this.language = language;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public BigDecimal getMonthlyAmount() {
        return monthlyAmount;
    }

    public void setMonthlyAmount(BigDecimal monthlyAmount) {
        this.monthlyAmount = monthlyAmount;
    }

    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    public void setJoiningDate(LocalDate joiningDate) {
        this.joiningDate = joiningDate;
    }

    public MemberStatus getStatus() {
        return status;
    }

    public void setStatus(MemberStatus status) {
        this.status = status;
    }

    public long getVersion() {
        return version;
    }
}
