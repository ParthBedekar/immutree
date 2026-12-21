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
public class UpdateBenchmark {

    @Param({"10000", "100000", "1000000"})
    int size;

    private PersistentTree<String, Integer> tree;
    private NodeID[] ids;
    private Random random;

    @Setup
    public void setup() {
        ids = new NodeID[size];
        List<PersistentDataNode<Integer>> nodes = new ArrayList<>(Collections.nCopies(size, null));
        // Balanced 8-ary tree built bottom-up: children of i are 8i+1 .. 8i+8
        for (int i = size - 1; i >= 0; i--) {
            List<PersistentDataNode<Integer>> children = new ArrayList<>();
            for (long c = 8L * i + 1; c <= 8L * i + 8 && c < size; c++) children.add(nodes.get((int) c));
            ids[i] = NodeID.generateUUID();
            nodes.set(i, new PDataNode<>(ids[i], i, children));
        }
        tree = TreeFactory.createTreeFromRoot(nodes.get(0), TreeType.N_ARY);
        random = new Random(42);
    }

    @Benchmark
    public Object updateRandomNode() {
        return tree.update(ids[random.nextInt(size)], random.nextInt());
    }
}