-- Allow short video clips in the existing private couple-media bucket.
-- Keep the bucket private and preserve the 20 MiB per-object limit.
update storage.buckets
set allowed_mime_types = array[
    'image/jpeg',
    'image/png',
    'image/webp',
    'image/heic',
    'video/mp4',
    'video/quicktime',
    'video/webm',
    'video/3gpp'
]
where id = 'duo-private';
