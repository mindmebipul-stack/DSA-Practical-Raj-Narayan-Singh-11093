package bloodbank.ds;

import java.util.Comparator;

/** Stable top-down merge sort, O(n log n) time, O(n) extra space. */
public final class Sorting {
    private Sorting() {}

    public static <T> void mergeSort(T[] a, Comparator<? super T> cmp) {
        if (a.length < 2) return;
        T[] aux = a.clone();
        sort(a, aux, 0, a.length, cmp);
    }

    private static <T> void sort(T[] a, T[] aux, int lo, int hi, Comparator<? super T> cmp) {
        if (hi - lo < 2) return;
        int mid = (lo + hi) >>> 1;
        sort(a, aux, lo, mid, cmp);
        sort(a, aux, mid, hi, cmp);
        if (cmp.compare(a[mid - 1], a[mid]) <= 0) return;   // already ordered: skip the merge
        System.arraycopy(a, lo, aux, lo, hi - lo);
        int i = lo, j = mid, k = lo;
        while (i < mid && j < hi) a[k++] = cmp.compare(aux[j], aux[i]) < 0 ? aux[j++] : aux[i++];
        while (i < mid) a[k++] = aux[i++];
        while (j < hi) a[k++] = aux[j++];
    }
}
