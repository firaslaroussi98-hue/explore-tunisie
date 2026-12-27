import { describe, expect, it, vi } from 'vitest';
import { ApiError } from '@shared/api/client';
import { share } from './answers.server';

describe('answers shared between visitors', () => {
  it('asks once for a few seconds', async () => {
    const ask = vi.fn().mockResolvedValue('list');
    await Promise.all([share('/activities?a', ask, 1_000), share('/activities?a', ask, 1_000)]);
    expect(await share('/activities?a', ask, 5_999)).toBe('list');
    expect(ask).toHaveBeenCalledTimes(1);
    await share('/activities?b', ask, 5_999);
    await share('/activities?a', ask, 6_001);
    expect(ask).toHaveBeenCalledTimes(3);
  });

  it('never keeps a failure or the free places', async () => {
    const ask = vi.fn().mockRejectedValueOnce(new Error('down')).mockResolvedValue('list');
    await expect(share('/categories', ask, 1_000)).rejects.toThrow('down');
    expect(await share('/categories', ask, 1_000)).toBe('list');
    const limited = share('/destinations', vi.fn().mockRejectedValue(new ApiError(429, 'TOO_MANY_REQUESTS')), 1_000);
    expect(await share('/destinations', vi.fn().mockResolvedValue('mine'), 1_000)).toBe('mine');
    await expect(limited).rejects.toBeInstanceOf(ApiError);
    await share('/activities/1/schedules', ask, 1_000);
    await share('/activities/1/schedules', ask, 1_000);
    expect(ask).toHaveBeenCalledTimes(4);
  });
});
