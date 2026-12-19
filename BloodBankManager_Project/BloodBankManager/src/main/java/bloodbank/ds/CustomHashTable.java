package bloodbank.ds;

import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Hash table written from scratch (no java.util.HashMap).
 * Collision handling: separate chaining. Capacity is always a power of two so the
 * bucket index is a cheap bit-mask; the table doubles when load factor > 0.75,
 * which keeps put/get/remove at O(1) amortised.
 */
public class CustomHashTable<K, V> implements Iterable<CustomHashTable.Entry<K, V>> {

    public static final class Entry<K, V> {
        private final K key;
        private V value;
        private Entry<K, V> next;

        Entry(K key, V value, Entry<K, V> next) {
            this.key = key;
            this.value = value;
            this.next = next;
        }

        public K getKey() { return key; }
        public V getValue() { return value; }
    }

    private static final int DEFAULT_CAPACITY = 16;
    private static final double MAX_LOAD_FACTOR = 0.75;

    private Entry<K, V>[] buckets;
    private int size;
    private int collisions;
    private int resizes;

    public CustomHashTable() { this(DEFAULT_CAPACITY); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public CustomHashTable(int initialCapacity) {
        int cap = DEFAULT_CAPACITY;
        while (cap < initialCapacity) cap <<= 1;
        buckets = (Entry<K, V>[]) new Entry[cap];
    }

    /** Spreads the bits of the key's hash so that low bits are well distributed. */
    private static int hash(Object key) {
        int h;
        if (key instanceof String s) {
            h = 5381;                                   // djb2
            for (int i = 0; i < s.length(); i++) h = ((h << 5) + h) + s.charAt(i);
        } else if (key instanceof Enum<?> e) {
            h = e.name().hashCode();                    // deterministic across runs
        } else {
            h = key.hashCode();
        }
        return h ^ (h >>> 16);
    }

    private int indexFor(Object key, int length) { return hash(key) & (length - 1); }

    public V put(K key, V value) {
        if (key == null) throw new IllegalArgumentException("null keys are not supported");
        int idx = indexFor(key, buckets.length);
        for (Entry<K, V> e = buckets[idx]; e != null; e = e.next) {
            if (e.key.equals(key)) {
                V old = e.value;
                e.value = value;
                return old;
            }
        }
        if (buckets[idx] != null) collisions++;
        buckets[idx] = new Entry<>(key, value, buckets[idx]);
        if (++size > buckets.length * MAX_LOAD_FACTOR) resize();
        return null;
    }

    public V get(K key) {
        if (key == null) return null;
        for (Entry<K, V> e = buckets[indexFor(key, buckets.length)]; e != null; e = e.next)
            if (e.key.equals(key)) return e.value;
        return null;
    }

    public boolean containsKey(K key) {
        if (key == null) return false;
        for (Entry<K, V> e = buckets[indexFor(key, buckets.length)]; e != null; e = e.next)
            if (e.key.equals(key)) return true;
        return false;
    }

    public V remove(K key) {
        if (key == null) return null;
        int idx = indexFor(key, buckets.length);
        Entry<K, V> prev = null;
        for (Entry<K, V> e = buckets[idx]; e != null; prev = e, e = e.next) {
            if (e.key.equals(key)) {
                if (prev == null) buckets[idx] = e.next; else prev.next = e.next;
                size--;
                return e.value;
            }
        }
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void resize() {
        Entry<K, V>[] old = buckets;
        Entry<K, V>[] bigger = (Entry<K, V>[]) new Entry[old.length * 2];
        for (Entry<K, V> head : old) {
            Entry<K, V> e = head;
            while (e != null) {
                Entry<K, V> next = e.next;
                int idx = indexFor(e.key, bigger.length);
                e.next = bigger[idx];
                bigger[idx] = e;
                e = next;
            }
        }
        buckets = bigger;
        resizes++;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }
    public int capacity() { return buckets.length; }
    public int collisions() { return collisions; }
    public int resizes() { return resizes; }
    public double loadFactor() { return (double) size / buckets.length; }

    /** Length of the longest chain – a quick health check of the hash function. */
    public int longestChain() {
        int max = 0;
        for (Entry<K, V> head : buckets) {
            int len = 0;
            for (Entry<K, V> e = head; e != null; e = e.next) len++;
            max = Math.max(max, len);
        }
        return max;
    }

    @Override
    public Iterator<Entry<K, V>> iterator() {
        return new Iterator<>() {
            private int bucket = -1;
            private Entry<K, V> nextEntry = advance(null);

            private Entry<K, V> advance(Entry<K, V> current) {
                if (current != null && current.next != null) return current.next;
                while (++bucket < buckets.length) if (buckets[bucket] != null) return buckets[bucket];
                return null;
            }

            @Override public boolean hasNext() { return nextEntry != null; }

            @Override public Entry<K, V> next() {
                if (nextEntry == null) throw new NoSuchElementException();
                Entry<K, V> result = nextEntry;
                nextEntry = advance(result);
                return result;
            }
        };
    }
}
