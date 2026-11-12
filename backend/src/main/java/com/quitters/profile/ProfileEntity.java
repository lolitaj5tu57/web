package com.quitters.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "profiles")
public class ProfileEntity {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "about_me")
    private String aboutMe;

    @Column(name = "my_goal")
    private String myGoal;

    @Column(name = "picture_file")
    private String pictureFile;

    protected ProfileEntity() {
    }

    public ProfileEntity(Long userId) {
        this.userId = userId;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getAboutMe() {
        return aboutMe;
    }

    public void setAboutMe(String aboutMe) {
        this.aboutMe = aboutMe;
    }

    public String getMyGoal() {
        return myGoal;
    }

    public void setMyGoal(String myGoal) {
        this.myGoal = myGoal;
    }

    public String getPictureFile() {
        return pictureFile;
    }

    public void setPictureFile(String pictureFile) {
        this.pictureFile = pictureFile;
    }
}
