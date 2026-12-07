-- M5.2 (correção) — a entidade Hold usa status (ACTIVE/EXPIRED/CONFIRMED),
-- mas a V6 só criou confirmed_at. Sem a coluna, qualquer consulta a hold falha
-- com "column h1_0.status does not exist".
ALTER TABLE hold
    ADD COLUMN status TEXT NOT NULL DEFAULT 'ACTIVE'
        CHECK (status IN ('ACTIVE', 'EXPIRED', 'CONFIRMED'));

-- Sincroniza com os dados existentes.
UPDATE hold SET status = 'CONFIRMED' WHERE confirmed_at IS NOT NULL;
UPDATE hold SET status = 'EXPIRED' WHERE confirmed_at IS NULL AND expires_at < now();
