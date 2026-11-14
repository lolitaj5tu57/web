package com.quitters.connection.dto;

/** Only the other user's id: {"id": 7}. The frontend loads name and picture separately. */
public record UserIdResponse(long id) {
}
