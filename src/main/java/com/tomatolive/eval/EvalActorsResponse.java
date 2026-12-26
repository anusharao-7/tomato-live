
package com.tomatolive.eval;

import java.util.List;
import java.util.UUID;

public record EvalActorsResponse(
        List<Actor> riders,
        List<Actor> restaurants,
        List<Actor> customers
) {
    public record Actor(
            UUID id,
            String token,
            Integer capacity
    ) {}
}
