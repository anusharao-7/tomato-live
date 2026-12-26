CREATE TABLE app_health (
    id BIGSERIAL PRIMARY KEY,
    message VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO app_health (message)
VALUES ('Tomato Live database connected successfully');