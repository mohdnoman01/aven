# Backend

Proposed platform: Supabase (Auth, PostgreSQL, Realtime, Storage and RLS).

No production project or migrations have been created. Before connecting a Supabase project:
- define local, staging and production environments;
- design schema, constraints and indexes;
- write and test RLS policies for every exposed table;
- create reversible migrations;
- define storage bucket policies and deletion workflows;
- document secret ownership and rotation.

Never commit service-role keys, database passwords or production exports.
