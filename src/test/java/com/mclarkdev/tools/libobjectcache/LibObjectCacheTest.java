package com.mclarkdev.tools.libobjectcache;

import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

public class LibObjectCacheTest {

	private static class Item extends LibObjectCacheCachedObject {
		@Override public boolean equals(Object other) { return other instanceof Item; }
		@Override public int hashCode() { return 1; }
	}

	@Test
	public void evenAnEqualReplacementSurvivesInspection() throws Exception {
		LibObjectCache cache = LibObjectCache.getCache("replace");
		CountDownLatch inspected = new CountDownLatch(1);
		CountDownLatch replaced = new CountDownLatch(1);
		cache.put("key", new Item() {
			@Override public boolean isExpired() {
				inspected.countDown();
				try {
					assertTrue(replaced.await(5, TimeUnit.SECONDS));
				} catch (InterruptedException e) {
					throw new AssertionError(e);
				}
				return true;
			}
		});
		Item fresh = new Item();
		FutureTask<Void> sweep = new FutureTask<>(() ->
				cache.expireOldObjects(item -> fail("Replacement must not expire")), null);
		new Thread(sweep).start();
		try {
			assertTrue(inspected.await(5, TimeUnit.SECONDS));
			cache.put("key", fresh);
		} finally {
			replaced.countDown();
		}
		sweep.get(5, TimeUnit.SECONDS);
		assertSame(fresh, cache.get("key"));
	}

	@Test
	public void rechecksExpiryAndNotifiesOnlyOnceAfterRemoval() {
		LibObjectCache cache = LibObjectCache.getCache("expire");
		Item refreshed = new Item() {
			@Override public boolean isExpired() {
				boolean expired = super.isExpired();
				setTimeout(_1H);
				return expired;
			}
		};
		refreshed.setTimeout(-1);
		cache.put("refresh", refreshed);
		Item expired = new Item();
		expired.setTimeout(-1);
		cache.put("expired", expired);
		List<LibObjectCacheCachedObject> callbacks = new ArrayList<>();
		cache.expireOldObjects(item -> {
			assertNull(cache.get("expired"));
			callbacks.add(item);
		});
		cache.expireOldObjects(callbacks::add);
		assertSame(refreshed, cache.get("refresh"));
		assertEquals(1, callbacks.size());
		assertSame(expired, callbacks.get(0));
	}
}
