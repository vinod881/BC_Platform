package com.bcmanager.winner;

import com.bcmanager.admin.Admin;
import com.bcmanager.collection.MonthlyCollection;
import com.bcmanager.common.persistence.CreatedEntity;
import com.bcmanager.group.BcGroup;
import com.bcmanager.member.Member;
import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "winners")
public class Winner extends CreatedEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id")
    private BcGroup bcGroup;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "collection_id")
    private MonthlyCollection collection;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "selected_by_admin_id")
    private Admin selectedBy;

    private BigDecimal payoutAmount;

    private String notes;

    public Winner() {
    }

    public BcGroup getBcGroup() {
        return bcGroup;
    }

    public void setBcGroup(BcGroup bcGroup) {
        this.bcGroup = bcGroup;
    }

    public MonthlyCollection getCollection() {
        return collection;
    }

    public void setCollection(MonthlyCollection collection) {
        this.collection = collection;
    }

    public Member getMember() {
        return member;
    }

    public void setMember(Member member) {
        this.member = member;
    }

    public Admin getSelectedBy() {
        return selectedBy;
    }

    public void setSelectedBy(Admin selectedBy) {
        this.selectedBy = selectedBy;
    }

    public BigDecimal getPayoutAmount() {
        return payoutAmount;
    }

    public void setPayoutAmount(BigDecimal payoutAmount) {
        this.payoutAmount = payoutAmount;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
