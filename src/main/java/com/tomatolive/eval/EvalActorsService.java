
package com.tomatolive.eval;

import com.tomatolive.restaurant.Restaurant;
import com.tomatolive.restaurant.RestaurantRepository;
import com.tomatolive.rider.Rider;
import com.tomatolive.rider.RiderRepository;
import com.tomatolive.security.JwtService;
import com.tomatolive.user.User;
import com.tomatolive.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class EvalActorsService {

    private final UserRepository userRepository;
    private final RiderRepository riderRepository;
    private final RestaurantRepository restaurantRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @Value("${app.eval.enabled:false}")
    private boolean enabled;

    public EvalActorsService(
            UserRepository userRepository,
            RiderRepository riderRepository,
            RestaurantRepository restaurantRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.riderRepository = riderRepository;
        this.restaurantRepository = restaurantRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public EvalActorsResponse createActors(EvalActorsRequest request) {

        if (!enabled) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Evaluation actors are disabled"
            );
        }

        List<EvalActorsResponse.Actor> riders = new ArrayList<>();
        List<EvalActorsResponse.Actor> restaurants = new ArrayList<>();
        List<EvalActorsResponse.Actor> customers = new ArrayList<>();

        for (int i = 0; i < request.riders(); i++) {
            User user = createUser("RIDER");

            Rider rider = new Rider();
            rider.setUserId(user.getId());
            rider.setCapacity(request.rider_capacity());
            rider.setActiveLoad(0);
            rider.setReservedLoad(0);
            rider.setOnline(false);

            rider = riderRepository.save(rider);

            riders.add(new EvalActorsResponse.Actor(
                    rider.getId(),
                    jwtService.generateToken(user.getId(), user.getRole()),
                    rider.getCapacity()
            ));
        }

        for (int i = 0; i < request.restaurants(); i++) {
            User user = createUser("RESTAURANT");

            Restaurant restaurant = new Restaurant();
            restaurant.setOwnerUserId(user.getId());
            restaurant.setName("Evaluation Restaurant " + (i + 1));
            restaurant.setAddress("Evaluation location");
            restaurant.setLatitude(request.near().lat());
            restaurant.setLongitude(request.near().lng());
            restaurant.setActive(true);

            restaurant = restaurantRepository.save(restaurant);

            restaurants.add(new EvalActorsResponse.Actor(
                    restaurant.getId(),
                    jwtService.generateToken(user.getId(), user.getRole()),
                    null
            ));
        }

        for (int i = 0; i < request.customers(); i++) {
            User user = createUser("CUSTOMER");

            customers.add(new EvalActorsResponse.Actor(
                    user.getId(),
                    jwtService.generateToken(user.getId(), user.getRole()),
                    null
            ));
        }

        return new EvalActorsResponse(riders, restaurants, customers);
    }

    private User createUser(String role) {

        User user = new User();

        user.setEmail(
                role.toLowerCase() + "-" + UUID.randomUUID() + "@eval.tomatolive.test"
        );

        user.setPasswordHash(
                passwordEncoder.encode(UUID.randomUUID().toString())
        );

        user.setRole(role);
        user.setActive(true);

        return userRepository.save(user);
    }
}
