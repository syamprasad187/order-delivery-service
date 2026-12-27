package com.delivery.evaluation;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/eval")
@ConditionalOnBooleanProperty("app.evaluation.enabled")
@Tag(name = "Evaluation")
class EvaluationController {

    private final ActorFactory actorFactory;

    EvaluationController(ActorFactory actorFactory) {
        this.actorFactory = actorFactory;
    }

    @PostMapping("/actors")
    @SecurityRequirements
    @Operation(summary = "Create test riders, restaurants and customers with access tokens")
    CreateActorsResponse createActors(@Valid @RequestBody CreateActorsRequest request) {
        return actorFactory.create(request);
    }
}
