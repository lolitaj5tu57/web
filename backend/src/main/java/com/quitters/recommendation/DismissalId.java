package com.quitters.recommendation;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

@Embeddable
public class DismissalId implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "dismissed_user_id")
    private Long dismissedUserId;

    protected DismissalId() {
    }

    public DismissalId(Long userId, Long dismissedUserId) {
        this.userId = userId;
        this.dismissedUserId = dismissedUserId;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getDismissedUserId() {
        return dismissedUserId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof DismissalId that)) {
            return false;
        }
        return Objects.equals(userId, that.userId)
                && Objects.equals(dismissedUserId, that.dismissedUserId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, dismissedUserId);
    }
}
