package com.quitters.connection;

import com.quitters.connection.dto.UserIdResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Connections and connection requests. {id} is always the other user's id.
 *
 * GET    /connection-requests              requests sent to me      -> [{id}]
 * POST   /connection-requests/{id}         send a request to them   -> 204
 * POST   /connection-requests/{id}/accept  accept their request     -> 204
 * POST   /connection-requests/{id}/dismiss dismiss their request    -> 204
 * GET    /connections                      who I am connected to    -> [{id}]
 * DELETE /connections/{id}                 disconnect               -> 204
 */
@RestController
public class ConnectionController {

    private final ConnectionService connectionService;

    public ConnectionController(ConnectionService connectionService) {
        this.connectionService = connectionService;
    }

    // JwtFilter stores the user id (a Long) as the principal
    @GetMapping("/connection-requests")
    List<UserIdResponse> incomingRequests(@AuthenticationPrincipal Long me) {
        return toResponse(connectionService.incomingRequests(me));
    }

    @PostMapping("/connection-requests/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sendRequest(@AuthenticationPrincipal Long me, @PathVariable long id) {
        connectionService.sendRequest(me, id);
    }

    @PostMapping("/connection-requests/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void acceptRequest(@AuthenticationPrincipal Long me, @PathVariable long id) {
        connectionService.acceptRequest(me, id);
    }

    @PostMapping("/connection-requests/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismissRequest(@AuthenticationPrincipal Long me, @PathVariable long id) {
        connectionService.dismissRequest(me, id);
    }

    @GetMapping("/connections")
    List<UserIdResponse> connections(@AuthenticationPrincipal Long me) {
        return toResponse(connectionService.connectedUserIds(me));
    }

    @DeleteMapping("/connections/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void disconnect(@AuthenticationPrincipal Long me, @PathVariable long id) {
        connectionService.disconnect(me, id);
    }

    private static List<UserIdResponse> toResponse(List<Long> userIds) {
        return userIds.stream().map(UserIdResponse::new).toList();
    }
}
