package org.pvb.persistenttree.bench;

import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.*;

import java.util.*;

public class IndexMemory {

    public static void main(String[] args) throws InterruptedException {
        for (int size : new int[]{10_000, 100_000, 1_000_000}) measure(size);
    }

    private static void measure(int size) throws InterruptedException {
        long empty = usedHeap();
        List<PersistentDataNode<Integer>> nodes = new ArrayList<>(Collections.nCopies(size, null));
        for (int i = size - 1; i >= 0; i--) {
            List<PersistentDataNode<Integer>> children = new ArrayList<>();
            for (long c = 8L * i + 1; c <= 8L * i + 8 && c < size; c++) children.add(nodes.get((int) c));
            nodes.set(i, new PDataNode<>(NodeID.generateUUID(), i, children));
        }
        PersistentDataNode<Integer> root = nodes.get(0);
        nodes = null; // keep only the tree itself

        long treeOnly = usedHeap();
        PersistentTree<String, Integer> tree = TreeFactory.createTreeFromRoot(root, TreeType.N_ARY);
        long indexed = usedHeap();

        long treeBytes = treeOnly - empty;
        long indexBytes = indexed - treeOnly;
        System.out.printf("nodes=%d tree=%.1f B/node index=%.1f B/node overhead=%.0f%%%n",
                size, (double) treeBytes / size, (double) indexBytes / size, 100.0 * indexBytes / treeBytes);
        Objects.requireNonNull(tree.getRoot()); // keeps the tree alive while measuring
    }

    private static long usedHeap() throws InterruptedException {
        for (int i = 0; i < 4; i++) {
            System.gc();
            Thread.sleep(100);
        }
        Runtime r = Runtime.getRuntime();
        return r.totalMemory() - r.freeMemory();
    }
}