package bloodbank.ds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

/**
 * Singly linked list with a tail pointer. Besides the usual operations it supports a
 * stable sorted insert, which lets the blood inventory stay ordered by expiry date
 * (First-Expiry-First-Out) without ever re-sorting.
 */
public class SinglyLinkedList<T> implements Iterable<T> {

    private static final class Node<T> {
        final T data;
        Node<T> next;
        Node(T data) { this.data = data; }
    }

    private Node<T> head;
    private Node<T> tail;
    private int size;

    public void addLast(T item) {
        Node<T> n = new Node<>(item);
        if (tail == null) head = tail = n; else { tail.next = n; tail = n; }
        size++;
    }

    /** Inserts after any elements that compare equal, so equal items keep arrival order. */
    public void insertSorted(T item, Comparator<? super T> cmp) {
        Node<T> n = new Node<>(item);
        if (head == null || cmp.compare(item, head.data) < 0) {
            n.next = head;
            head = n;
            if (tail == null) tail = n;
        } else {
            Node<T> cur = head;
            while (cur.next != null && cmp.compare(item, cur.next.data) >= 0) cur = cur.next;
            n.next = cur.next;
            cur.next = n;
            if (n.next == null) tail = n;
        }
        size++;
    }

    public T peekFirst() { return head == null ? null : head.data; }

    public T removeFirst() {
        if (head == null) throw new NoSuchElementException("list is empty");
        T data = head.data;
        head = head.next;
        if (head == null) tail = null;
        size--;
        return data;
    }

    /** Removes every element matching the predicate in one pass; returns how many were removed. */
    public int removeIf(Predicate<? super T> filter) {
        int removed = 0;
        while (head != null && filter.test(head.data)) { head = head.next; removed++; }
        if (head == null) { tail = null; size -= removed; return removed; }
        Node<T> cur = head;
        while (cur.next != null) {
            if (filter.test(cur.next.data)) { cur.next = cur.next.next; removed++; }
            else cur = cur.next;
        }
        tail = cur;
        size -= removed;
        return removed;
    }

    public int size() { return size; }
    public boolean isEmpty() { return size == 0; }

    public List<T> toList() {
        List<T> out = new ArrayList<>(size);
        for (T t : this) out.add(t);
        return out;
    }

    @Override
    public Iterator<T> iterator() {
        return new Iterator<>() {
            private Node<T> cur = head;
            @Override public boolean hasNext() { return cur != null; }
            @Override public T next() {
                if (cur == null) throw new NoSuchElementException();
                T d = cur.data;
                cur = cur.next;
                return d;
            }
        };
    }
}
