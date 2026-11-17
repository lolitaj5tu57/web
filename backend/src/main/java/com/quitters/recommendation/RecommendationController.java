package com.quitters.recommendation;

import com.quitters.connection.dto.UserIdResponse;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET  /recommendations              my top 10, best first -> [{id}] (ids only, the brief's rule)
 * POST /recommendations/{id}/dismiss never show them again  -> 204
 */
@RestController
public class RecommendationController {

    private final RecommendationService recommendationService;

    public RecommendationController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    // JwtFilter stores the user id (a Long) as the principal
    @GetMapping("/recommendations")
    List<UserIdResponse> recommendations(@AuthenticationPrincipal Long me) {
        return recommendationService.recommend(me).stream().map(UserIdResponse::new).toList();
    }

    @PostMapping("/recommendations/{id}/dismiss")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dismiss(@AuthenticationPrincipal Long me, @PathVariable long id) {
        recommendationService.dismiss(me, id);
    }
}
