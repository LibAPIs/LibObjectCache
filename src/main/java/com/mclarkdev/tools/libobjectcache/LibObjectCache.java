package com.mclarkdev.tools.libobjectcache;

import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentHashMap.KeySetView;

import com.mclarkdev.tools.libmetrics.LibMetrics;

/**
 * LibObjectCache // LibObjectCache
 * 
 * A simple java helper library for managing a cache of objects.
 * 
 * @author Matthew R. Clark (MClarkDev.com, 2021-2026)
 */
public class LibObjectCache {

	/** Receives entries removed during an explicit expiry scan. */
	public interface LibObjectCacheExpiredObjectHandler {
		/**
		 * Called synchronously after removal and outside the object lock.
		 * Entries refreshed or replaced before removal do not trigger this callback.
		 *
		 * @param object expired instance removed from the cache
		 */
		public void onObjectExpired(LibObjectCacheCachedObject object);
	}

	private static ConcurrentHashMap<String, LibObjectCache> caches = new ConcurrentHashMap<>();

	private final String name;
	private final LibMetrics stats;
	private final ConcurrentHashMap<String, LibObjectCacheCachedObject> cache;

	/**
	 * Create a new basic object cache.
	 * 
	 * @param name the name of the cache
	 */
	private LibObjectCache(String name) {

		this.name = name;
		this.stats = LibMetrics.instance();
		this.cache = new ConcurrentHashMap<>();
	}

	/**
	 * Returns the name of the cache.
	 * 
	 * @return name of the cache
	 */
	public String getName() {

		return name;
	}

	/**
	 * Put an object in the cache.
	 * 
	 * @param key   the object key
	 * @param value the object value
	 */
	public void put(String key, LibObjectCacheCachedObject value) {

		stats.hitCounter("cache", name, "add");
		cache.put(key, value);
	}

	/**
	 * Returns the number of items in the cache.
	 * 
	 * @return number of items
	 */
	public int count() {

		return cache.size();
	}

	/** Removes expired entries without notifying a handler. */
	public void expireOldObjects() {

		expireOldObjects(null);
	}

	/**
	 * Rechecks expiry under the object lock and removes only the observed instance.
	 *
	 * @param callback handler called for each successful removal, or {@code null} for none
	 */
	public void expireOldObjects(LibObjectCacheExpiredObjectHandler callback) {

		for (Map.Entry<String, LibObjectCacheCachedObject> entry : cache.entrySet()) {
			LibObjectCacheCachedObject observed = entry.getValue();
			if (!observed.isExpired()) {
				continue;
			}

			// A refresh, replacement or competing sweep can win after inspection.
			AtomicBoolean removed = new AtomicBoolean();
			synchronized (observed) {
				if (!observed.isExpired()) {
					continue;
				}
				cache.computeIfPresent(entry.getKey(), (key, current) -> {
					if (current != observed) {
						return current;
					}
					removed.set(true);
					return null;
				});
			}
			if (removed.get()) {
				stats.hitCounter("cache", name, "remove");
				if (callback != null) {
					callback.onObjectExpired(observed);
				}
			}
		}
	}

	/**
	 * Looks up an entry without checking expiry or refreshing its timeout.
	 *
	 * @param key cache key
	 * @return stored object, possibly expired, or {@code null} if absent
	 */
	public LibObjectCacheCachedObject get(String key) {

		if (cache.containsKey(key)) {
			stats.hitCounter("cache", name, "hit");
		} else {
			stats.hitCounter("cache", name, "miss");
		}

		return cache.get(key);
	}

	/**
	 * Returns a view backed by the cache. Removing a key from the view also removes its entry.
	 *
	 * @return live set of keys
	 */
	public KeySetView<String, LibObjectCacheCachedObject> getKeys() {
		return cache.keySet();
	}

	/**
	 * Removes an object from the cache with the given key.
	 * 
	 * @param key the object key
	 * @return the object value
	 */
	public LibObjectCacheCachedObject remove(String key) {

		stats.hitCounter("cache", name, "remove");
		return cache.remove(key);
	}

	/**
	 * Removes all items from the cache.
	 */
	public void clearCache() {

		synchronized (cache) {

			double num = cache.size();
			stats.hitCounter(num, "cache", name, "clear");
			cache.clear();
		}
	}

	/**
	 * Returns an instance of the given cache.
	 * 
	 * @param name name of the cache
	 * @return the cache instance
	 */
	public static synchronized LibObjectCache getCache(String name) {

		if (!caches.containsKey(name)) {
			caches.put(name, new LibObjectCache(name));
		}

		return caches.get(name);
	}
}
