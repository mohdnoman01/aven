INSERT INTO public.rooms (community_id, name, room_type, is_direct)
SELECT 'default', 'General', 'TEXT', false
WHERE NOT EXISTS (
  SELECT 1 FROM public.rooms
  WHERE community_id = 'default' AND name = 'General' AND is_direct = false
);
