-- Add author_id to track who created the post
ALTER TABLE blog_posts 
ADD COLUMN author_id VARCHAR(255);

-- Add view_count to track popularity
ALTER TABLE blog_posts 
ADD COLUMN view_count BIGINT NOT NULL DEFAULT 0;

-- Optional: Create index on author_id for faster lookups
CREATE INDEX idx_blog_posts_author_id ON blog_posts(author_id);
