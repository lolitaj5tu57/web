package com.quitters.picture.dto;

/** The authenticated picture endpoint; null means the UI should display 👤. */
public record PictureResponse(String pictureUrl) {
}
