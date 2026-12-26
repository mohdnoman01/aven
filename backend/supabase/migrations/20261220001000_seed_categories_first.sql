-- Fix ordering: the legacy category mapping in the previous migration ran
-- before any category rows existed, so the foreign key rejected it. Seed
-- the category rows first, then apply the same mapping.

INSERT INTO public.interest_categories (id, label, sort_order) VALUES
  ('ai_data', 'AI and Data', 6),
  ('anime_manga', 'Anime and Manga', 4),
  ('art_design', 'Art and Design', 12),
  ('books_writing', 'Books and Writing', 14),
  ('career', 'Career and Jobs', 26),
  ('cars_bikes', 'Cars and Bikes', 21),
  ('creators', 'Content Creation', 27),
  ('education', 'Education and Study', 9),
  ('fashion_beauty', 'Fashion and Beauty', 20),
  ('finance', 'Money and Finance', 8),
  ('fitness_wellness', 'Fitness and Wellness', 16),
  ('food', 'Food and Cooking', 17),
  ('gaming', 'Gaming', 1),
  ('hobbies', 'Hobbies and Making', 25),
  ('humor_social', 'Fun and Hangouts', 23),
  ('languages', 'Languages and Culture', 10),
  ('movies_tv', 'Movies and TV', 3),
  ('music', 'Music', 2),
  ('performing_arts', 'Performing Arts', 24),
  ('pets_animals', 'Pets and Animals', 19),
  ('photo_video', 'Photography and Video', 13),
  ('programming', 'Programming and Software', 5),
  ('science_space', 'Science and Space', 11),
  ('society', 'Society and Impact', 28),
  ('sports', 'Sports', 15),
  ('startups_business', 'Startups and Business', 7),
  ('tech_gadgets', 'Tech and Gadgets', 22),
  ('travel_outdoors', 'Travel and Outdoors', 18)
ON CONFLICT (id) DO UPDATE SET label = EXCLUDED.label, sort_order = EXCLUDED.sort_order;

UPDATE public.interests SET category_id = 'art_design' WHERE id = 'design';
UPDATE public.interests SET category_id = 'music' WHERE id = 'sound';
UPDATE public.interests SET category_id = 'programming' WHERE id = 'build';
UPDATE public.interests SET category_id = 'books_writing' WHERE id = 'writing';
UPDATE public.interests SET category_id = 'movies_tv' WHERE id = 'film';
UPDATE public.interests SET category_id = 'food' WHERE id = 'food';
UPDATE public.interests SET is_active = false WHERE id = 'default';
