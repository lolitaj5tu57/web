package com.quitters.picture;

import com.quitters.picture.dto.PictureResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Authenticated picture reads and owner-only uploads and deletes. */
@RestController
public class PictureController {

    private final PictureService pictures;

    public PictureController(PictureService pictures) {
        this.pictures = pictures;
    }

    @GetMapping("/users/{userId}/picture")
    public ResponseEntity<byte[]> getPicture(@AuthenticationPrincipal Long viewerId,
            @PathVariable Long userId) {
        byte[] image = pictures.getPicture(viewerId, userId);
        if (image == null) {
            return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .contentType(MediaType.IMAGE_PNG).body(image);
    }

    @PostMapping(value = "/me/picture", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PictureResponse uploadPicture(@AuthenticationPrincipal Long userId,
            @RequestParam("file") MultipartFile file) {
        return pictures.uploadPicture(userId, file);
    }

    @DeleteMapping("/me/picture")
    public ResponseEntity<Void> deletePicture(@AuthenticationPrincipal Long userId) {
        pictures.deletePicture(userId);
        return ResponseEntity.noContent().build();
    }
}
