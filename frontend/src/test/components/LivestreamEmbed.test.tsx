import { describe, it, expect } from 'vitest';
import { toEmbedUrl } from '../../components/shared/LivestreamEmbed';

describe('toEmbedUrl', () => {
  it('maps youtube watch url to embed url', () => {
    expect(toEmbedUrl({ provider: 'YOUTUBE', url: 'https://www.youtube.com/watch?v=dQw4w9WgXcQ' }))
      .toBe('https://www.youtube.com/embed/dQw4w9WgXcQ');
  });

  it('maps youtu.be short url to embed url', () => {
    expect(toEmbedUrl({ provider: 'YOUTUBE', url: 'https://youtu.be/dQw4w9WgXcQ' }))
      .toBe('https://www.youtube.com/embed/dQw4w9WgXcQ');
  });

  it('maps youtube live url to embed url', () => {
    expect(toEmbedUrl({ provider: 'YOUTUBE', url: 'https://www.youtube.com/live/dQw4w9WgXcQ' }))
      .toBe('https://www.youtube.com/embed/dQw4w9WgXcQ');
  });

  it('maps twitch channel url to player url', () => {
    const out = toEmbedUrl({ provider: 'TWITCH', url: 'https://twitch.tv/dtached' });
    expect(out).toContain('channel=dtached');
    expect(out).toContain('parent=');
  });

  it('maps twitch video url to player url', () => {
    const out = toEmbedUrl({ provider: 'TWITCH', url: 'https://twitch.tv/videos/123456789' });
    expect(out).toContain('video=v123456789');
  });

  it('maps vimeo url to player url', () => {
    expect(toEmbedUrl({ provider: 'VIMEO', url: 'https://vimeo.com/1234567' }))
      .toBe('https://player.vimeo.com/video/1234567');
  });

  it('passes through https custom url', () => {
    expect(toEmbedUrl({ provider: 'CUSTOM', url: 'https://stream.example.com/live.m3u8' }))
      .toBe('https://stream.example.com/live.m3u8');
  });

  it('rejects non-https custom url', () => {
    expect(toEmbedUrl({ provider: 'CUSTOM', url: 'http://insecure.example.com' })).toBeNull();
  });

  it('returns null for unrecognized youtube urls', () => {
    expect(toEmbedUrl({ provider: 'YOUTUBE', url: 'https://example.com' })).toBeNull();
  });
});
