import { describe, expect, it } from 'vitest';
import {
  formatCount,
  formatFileSize,
  getInitials,
  isExpiringSoon,
  shortenHash,
} from '../lib/formatters';

describe('formatters', () => {
  it('shortens SHA-256 hashes cleanly', () => {
    expect(shortenHash('a3f91234567890abcdefc21e')).toBe('a3f9…c21e');
    expect(shortenHash('')).toBe('—');
  });

  it('formats file sizes in readable units', () => {
    expect(formatFileSize(512)).toBe('512 B');
    expect(formatFileSize(2048)).toBe('2.00 KB');
    expect(formatFileSize(5 * 1024 * 1024)).toBe('5.00 MB');
  });

  it('formats counts and initials', () => {
    expect(formatCount(4862)).toBe('4,862');
    expect(getInitials('Ananya Sharma')).toBe('AS');
    expect(getInitials('Admin')).toBe('AD');
  });

  it('detects shares expiring soon', () => {
    const inTwoHours = new Date(Date.now() + 2 * 60 * 60 * 1000).toISOString();
    const inTenDays = new Date(Date.now() + 10 * 24 * 60 * 60 * 1000).toISOString();
    expect(isExpiringSoon(inTwoHours, 24)).toBe(true);
    expect(isExpiringSoon(inTenDays, 24)).toBe(false);
  });
});
