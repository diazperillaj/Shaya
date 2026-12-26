-- Roles de base de datos del chatbot (idempotente).
--
-- Uso (dev y servidor, una sola vez por entorno):
--   docker compose exec -T db psql -U $DB_USER -d $DB_NAME \
--     -v ro_pass='<CHATBOT_RO_PASSWORD>' -v app_pass='<CHATBOT_APP_PASSWORD>' \
--     -f - < chatbot/scripts/init_db_roles.sql
--
-- chatbot_ro : SOLO SELECT sobre schema public (datos del negocio).
--              Los DEFAULT PRIVILEGES cubren tablas futuras del backend.
-- chatbot_app: dueño del schema chat (historial del chatbot).

DO $$ BEGIN
    CREATE ROLE chatbot_ro LOGIN;
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

DO $$ BEGIN
    CREATE ROLE chatbot_app LOGIN;
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;

-- Las contraseñas se (re)asignan siempre: correr el script de nuevo las rota.
ALTER ROLE chatbot_ro PASSWORD :'ro_pass';
ALTER ROLE chatbot_app PASSWORD :'app_pass';

-- Lectura del negocio (tablas actuales y futuras)
GRANT USAGE ON SCHEMA public TO chatbot_ro;
GRANT SELECT ON ALL TABLES IN SCHEMA public TO chatbot_ro;
ALTER DEFAULT PRIVILEGES IN SCHEMA public GRANT SELECT ON TABLES TO chatbot_ro;

-- Schema propio del chatbot
CREATE SCHEMA IF NOT EXISTS chat AUTHORIZATION chatbot_app;
