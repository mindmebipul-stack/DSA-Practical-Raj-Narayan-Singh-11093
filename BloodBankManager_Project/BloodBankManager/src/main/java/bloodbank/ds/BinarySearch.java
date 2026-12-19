package bloodbank.ds;

import java.util.Comparator;
import java.util.function.Function;

/**
 * Binary-search helpers over an array that is already sorted by the extracted key.
 * lowerBound/upperBound return a half-open range [lower, upper) so that every record with a
 * matching key (e.g. all donors in one city) is found in O(log n + k).
 */
public final class BinarySearch {
    private BinarySearch() {}

    /** First index whose key is >= the given key (a.length if none). */
    public static <T, K> int lowerBound(T[] a, K key, Function<T, K> keyOf, Comparator<? super K> cmp) {
        int lo = 0, hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cmp.compare(keyOf.apply(a[mid]), key) < 0) lo = mid + 1; else hi = mid;
        }
        return lo;
    }

    /** First index whose key is > the given key (a.length if none). */
    public static <T, K> int upperBound(T[] a, K key, Function<T, K> keyOf, Comparator<? super K> cmp) {
        int lo = 0, hi = a.length;
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (cmp.compare(keyOf.apply(a[mid]), key) <= 0) lo = mid + 1; else hi = mid;
        }
        return lo;
    }
}
