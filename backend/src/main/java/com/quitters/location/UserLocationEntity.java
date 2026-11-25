package com.quitters.location;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

@Entity
@Table(name = "user_locations")
public class UserLocationEntity {

    @Id
    @Column(name = "user_id")
    private Long userId;

    @JdbcTypeCode(SqlTypes.GEOGRAPHY)
    @Column(columnDefinition = "geography(Point, 4326)")
    private Point location;

    @Column(name = "max_radius_km", nullable = false)
    private int maxRadiusKm = 25;

    protected UserLocationEntity() {
    }

    public UserLocationEntity(Long userId) {
        this.userId = userId;
    }

    public Point getLocation() {
        return location;
    }

    public void setLocation(Point location) {
        this.location = location;
    }

    public int getMaxRadiusKm() {
        return maxRadiusKm;
    }

    public void setMaxRadiusKm(int maxRadiusKm) {
        this.maxRadiusKm = maxRadiusKm;
    }
}
