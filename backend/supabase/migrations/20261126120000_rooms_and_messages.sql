CREATE TABLE IF NOT EXISTS "public"."rooms" (
  "id" uuid NOT NULL DEFAULT gen_random_uuid(),
  "community_id" text NOT NULL,
  "name" text NOT NULL,
  "room_type" text NOT NULL DEFAULT 'TEXT' CHECK ("room_type" IN ('TEXT', 'VOICE')),
  "created_at" timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "rooms_pkey" PRIMARY KEY ("id")
);

CREATE TABLE IF NOT EXISTS "public"."room_members" (
  "room_id" uuid NOT NULL REFERENCES "public"."rooms"("id") ON DELETE CASCADE,
  "user_id" uuid NOT NULL REFERENCES "auth"."users"("id") ON DELETE CASCADE,
  "joined_at" timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "room_members_pkey" PRIMARY KEY ("room_id", "user_id")
);

CREATE TABLE IF NOT EXISTS "public"."messages" (
  "id" uuid NOT NULL DEFAULT gen_random_uuid(),
  "room_id" uuid NOT NULL REFERENCES "public"."rooms"("id") ON DELETE CASCADE,
  "sender_id" uuid NOT NULL REFERENCES "auth"."users"("id") ON DELETE CASCADE,
  "sender_name" text NOT NULL DEFAULT '',
  "sender_avatar_url" text,
  "body" text NOT NULL CHECK (char_length("body") BETWEEN 1 AND 2000),
  "created_at" timestamp with time zone NOT NULL DEFAULT now(),
  CONSTRAINT "messages_pkey" PRIMARY KEY ("id")
);

CREATE INDEX IF NOT EXISTS "messages_room_id_created_at_idx" ON "public"."messages" ("room_id", "created_at");
CREATE INDEX IF NOT EXISTS "room_members_user_id_idx" ON "public"."room_members" ("user_id");

ALTER TABLE "public"."rooms" ENABLE ROW LEVEL SECURITY;
ALTER TABLE "public"."room_members" ENABLE ROW LEVEL SECURITY;
ALTER TABLE "public"."messages" ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Authenticated users can browse rooms" ON "public"."rooms"
  FOR SELECT TO "authenticated" USING (true);

CREATE POLICY "Users can see their own room membership" ON "public"."room_members"
  FOR SELECT TO "authenticated" USING ((auth.uid() = user_id));

CREATE POLICY "Users can join rooms" ON "public"."room_members"
  FOR INSERT TO "authenticated" WITH CHECK ((auth.uid() = user_id));

CREATE POLICY "Users can leave rooms" ON "public"."room_members"
  FOR DELETE TO "authenticated" USING ((auth.uid() = user_id));

CREATE POLICY "Members can read room messages" ON "public"."messages"
  FOR SELECT TO "authenticated" USING (
    EXISTS (
      SELECT 1 FROM "public"."room_members" rm
      WHERE rm.room_id = messages.room_id AND rm.user_id = auth.uid()
    )
  );

CREATE POLICY "Members can send messages as themselves" ON "public"."messages"
  FOR INSERT TO "authenticated" WITH CHECK (
    (auth.uid() = sender_id) AND EXISTS (
      SELECT 1 FROM "public"."room_members" rm
      WHERE rm.room_id = messages.room_id AND rm.user_id = auth.uid()
    )
  );

REVOKE ALL ON "public"."rooms" FROM "anon", "authenticated";
GRANT SELECT ON "public"."rooms" TO "authenticated";

REVOKE ALL ON "public"."room_members" FROM "anon", "authenticated";
GRANT SELECT, INSERT, DELETE ON "public"."room_members" TO "authenticated";

REVOKE ALL ON "public"."messages" FROM "anon", "authenticated";
GRANT SELECT, INSERT ON "public"."messages" TO "authenticated";

GRANT ALL ON "public"."rooms" TO "service_role";
GRANT ALL ON "public"."room_members" TO "service_role";
GRANT ALL ON "public"."messages" TO "service_role";
