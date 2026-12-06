-- M5.2 — hold/confirm de estoque (ADR-005)
-- Um hold bloqueia allotment por noite por um TTL; confirm converte em reserva firme.
-- Expiracao e confirmacao sao mutuamente exclusivas: uma noite so tem um hold ativo por vez.
-- btree_gist habilita operadores = (bigint/date) no indice GiST do EXCLUDE abaixo.
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE hold
(
    id          UUID PRIMARY KEY,
    hold_id     UUID      NOT NULL,   -- agrupa as noites de um mesmo hold
    api_client_id UUID    NOT NULL REFERENCES api_client (id),
    room_type_id BIGINT   NOT NULL REFERENCES room_type (id),
    rate_plan_id BIGINT   NOT NULL REFERENCES rate_plan (id),
    stay_date   DATE      NOT NULL,
    allotment   INT       NOT NULL CHECK (allotment > 0),
    expires_at  TIMESTAMPTZ NOT NULL,
    confirmed_at TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT hold_one_active_per_night EXCLUDE USING gist (
        room_type_id WITH =,
        stay_date WITH =,
        tstzrange(expires_at, 'infinity', '[)') WITH &&
    ) WHERE (confirmed_at IS NULL),

    CONSTRAINT hold_not_confirmed_and_expired CHECK (
        confirmed_at IS NULL OR expires_at IS NULL OR confirmed_at <= expires_at
    )
);

CREATE INDEX hold_by_client ON hold (api_client_id);
CREATE INDEX hold_by_hold_id ON hold (hold_id);
CREATE INDEX hold_active_by_night ON hold (room_type_id, stay_date) WHERE confirmed_at IS NULL;
