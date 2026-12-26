
package com.tomatolive.eval;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

public record EvalActorsRequest(

        @NotNull
        @Min(0)
        @Max(500)
        Integer riders,

        @NotNull
        @Min(0)
        @Max(100)
        Integer restaurants,

        @NotNull
        @Min(0)
        @Max(500)
        Integer customers,

        @NotNull
        @Valid
        Near near,

        @NotNull
        @Min(1)
        @Max(10)
        Integer rider_capacity

) {
    public record Near(
            @NotNull
            @DecimalMin("-90.0")
            @DecimalMax("90.0")
            Double lat,

            @NotNull
            @DecimalMin("-180.0")
            @DecimalMax("180.0")
            Double lng
    ) {}
}
