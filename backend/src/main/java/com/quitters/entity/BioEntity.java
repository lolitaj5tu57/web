package com.quitters.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "bios")
public class BioEntity {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "city_id")
    private Long cityId;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] struggles = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] beaten = new String[0];

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(nullable = false, columnDefinition = "text[]")
    private String[] instead = new String[0];

    private String chronotype;

    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(name = "check_in_styles", nullable = false, columnDefinition = "text[]")
    private String[] checkInStyles = new String[0];

    private String tone;

    protected BioEntity() {
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public Long getCityId() {
        return cityId;
    }

    public void setCityId(Long cityId) {
        this.cityId = cityId;
    }

    public String[] getStruggles() {
        return struggles;
    }

    public void setStruggles(String[] struggles) {
        this.struggles = struggles;
    }

    public String[] getBeaten() {
        return beaten;
    }

    public void setBeaten(String[] beaten) {
        this.beaten = beaten;
    }

    public String[] getInstead() {
        return instead;
    }

    public void setInstead(String[] instead) {
        this.instead = instead;
    }

    public String getChronotype() {
        return chronotype;
    }

    public void setChronotype(String chronotype) {
        this.chronotype = chronotype;
    }

    public String[] getCheckInStyles() {
        return checkInStyles;
    }

    public void setCheckInStyles(String[] checkInStyles) {
        this.checkInStyles = checkInStyles;
    }

    public String getTone() {
        return tone;
    }

    public void setTone(String tone) {
        this.tone = tone;
    }
}
