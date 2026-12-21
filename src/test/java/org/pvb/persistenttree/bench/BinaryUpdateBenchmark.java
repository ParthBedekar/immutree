package org.pvb.persistenttree.bench;

import org.openjdk.jmh.annotations.*;
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.*;

import java.util.*;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Thread)
@Warmup(iterations = 3, time = 2)
@Measurement(iterations = 5, time = 2)
@Fork(value = 2, jvmArgs = "-Xmx2g")
public class BinaryUpdateBenchmark {

    @Param({"10000", "100000", "1000000"})
    int size;

    private PersistentTree<String, Integer> tree;
    private NodeID[] ids;
    private Random random;

    @Setup
    public void setup() {
        ids = new NodeID[size];
        List<BinaryDataNode<Integer>> nodes = new ArrayList<>(Collections.nCopies(size, null));
        // Complete binary tree built bottom-up: children of i are 2i+1 and 2i+2
        for (int i = size - 1; i >= 0; i--) {
            long l = 2L * i + 1, r = 2L * i + 2;
            BinaryDataNode<Integer> left = l < size ? nodes.get((int) l) : null;
            BinaryDataNode<Integer> right = r < size ? nodes.get((int) r) : null;
            ids[i] = NodeID.generateUUID();
            nodes.set(i, new PBinaryDataNode<>(ids[i], i, left, right));
        }
        tree = TreeFactory.createTreeFromRoot(nodes.get(0), TreeType.BINARY);
        random = new Random(42);
    }

    @Benchmark
    public Object updateRandomNode() {
        return tree.update(ids[random.nextInt(size)], random.nextInt());
    }
}