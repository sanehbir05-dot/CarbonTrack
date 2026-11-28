package com.carbontrack.ai;

import com.carbontrack.common.CurrentUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    public record AskRequest(@NotBlank @Size(max = 500) String question) {
    }

    private final ForecastService forecast;
    private final AnomalyService anomalies;
    private final AssistantService assistant;
    private final AssistantRateLimiter limiter;
    private final CurrentUser currentUser;

    public AiController(ForecastService forecast, AnomalyService anomalies, AssistantService assistant,
                        AssistantRateLimiter limiter, CurrentUser currentUser) {
        this.forecast = forecast;
        this.anomalies = anomalies;
        this.assistant = assistant;
        this.limiter = limiter;
        this.currentUser = currentUser;
    }

    @GetMapping("/forecast")
    public ForecastResponse forecast(@RequestParam(defaultValue = "6") int months) {
        return forecast.forecast(currentUser.companyId(), months);
    }

    @GetMapping("/anomalies")
    public List<Anomaly> anomalies(@RequestParam(required = false) Integer year) {
        return anomalies.anomalies(currentUser.companyId(), year);
    }

    @PostMapping("/assistant")
    public AssistantAnswer assistant(@Valid @RequestBody AskRequest req) {
        limiter.check(currentUser.userId());
        return assistant.ask(currentUser.companyId(), req.question());
    }
}
