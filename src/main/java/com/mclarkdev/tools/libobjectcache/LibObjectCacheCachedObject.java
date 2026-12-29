package com.mclarkdev.tools.libobjectcache;

/**
 * LibObjectCache // LibObjectCacheCachedObject
 * 
 * @author Matthew R. Clark (MClarkDev.com, 2021-2026)
 */
public abstract class LibObjectCacheCachedObject {

	/** One second in milliseconds. */
	public static final long _1S = (1000);
	/** One minute in milliseconds. */
	public static final long _1M = (_1S * 60);
	/** One hour in milliseconds. */
	public static final long _1H = (_1M * 60);
	/** One 24-hour day in milliseconds. */
	public static final long _1D = (_1H * 24);

	private final long timeCreated;
	private long timeTimeout;
	private long timeTouched;
	private double touchCount;

	/**
	 * Records the first touch and sets a one-hour timeout.
	 */
	public LibObjectCacheCachedObject() {

		this.timeCreated = System.currentTimeMillis();

		this.touch();
		this.setTimeout(_1H);
	}

	/**
	 * Returns the number of times the object has been touched
	 * 
	 * @return number of touches
	 */
	public synchronized double getTouchCount() {
		return this.touchCount;
	}

	/**
	 * Returns the object timeout setting.
	 * 
	 * @return timeout in milliseconds
	 */
	public synchronized long getTimeout() {
		return this.timeTimeout;
	}

	/**
	 * Returns the time the object was initially created.
	 * 
	 * @return time of creation in milliseconds since the Unix epoch
	 */
	public long getTimeCreated() {
		return this.timeCreated;
	}

	/**
	 * Returns the time the object was last touched.
	 * 
	 * @return last touched time in milliseconds since the Unix epoch
	 */
	public synchronized long getTimeLastSeen() {
		return this.timeTouched;
	}

	/**
	 * Returns the time at which the object expires.
	 * 
	 * @return expiration time in milliseconds since the Unix epoch
	 */
	public synchronized long getTimeExpires() {
		return this.timeTouched + this.timeTimeout;
	}

	/**
	 * Set the expiration timeout for the object.
	 * 
	 * @param timeout milliseconds from the last touch, which this call leaves unchanged
	 */
	public synchronized void setTimeout(long timeout) {
		this.timeTimeout = timeout;
	}

	/**
	 * Update the last touched time of the object.
	 */
	protected synchronized void touch() {

		touchCount++;
		timeTouched = System.currentTimeMillis();
	}

	/**
	 * Returns true if the object is expired.
	 * 
	 * @return object expired
	 */
	public synchronized boolean isExpired() {
		return ((timeTouched + timeTimeout) < System.currentTimeMillis());
	}
}
