
package com.tomatolive.eval;

import com.tomatolive.common.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/eval")
public class EvalActorsController {

    private final EvalActorsService evalActorsService;

    public EvalActorsController(EvalActorsService evalActorsService) {
        this.evalActorsService = evalActorsService;
    }

    @PostMapping("/actors")
    public ResponseEntity<ApiResponse<EvalActorsResponse>> createActors(
            @Valid @RequestBody EvalActorsRequest request
    ) {
        EvalActorsResponse response =
                evalActorsService.createActors(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Evaluation actors created successfully",
                        response
                ));
    }
}
