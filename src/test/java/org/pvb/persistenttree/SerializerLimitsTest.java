package org.pvb.persistenttree;

import org.junit.jupiter.api.Test;
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.*;
import org.pvb.persistenttree.serial.TreeSerializer;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SerializerLimitsTest {

    private final TreeSerializer<String, Integer> serializer = new TreeSerializer<>(Integer.class);

    @Test
    void veryDeepTreeRoundTrips() {
        PersistentDataNode<Integer> node = new PDataNode<>(NodeID.generateUUID(), 0, List.of());
        for (int i = 1; i < 100_000; i++) {
            node = new PDataNode<>(NodeID.generateUUID(), i, List.of(node));
        }
        PersistentTree<String, Integer> tree = TreeFactory.createTreeFromRoot(node, TreeType.N_ARY);

        String json = serializer.serialize(tree);
        assertEquals(json, serializer.serialize(serializer.deserialize(json, TreeType.N_ARY)));
    }

    @Test
    void emptyTreeRoundTrips() {
        for (TreeType type : TreeType.values()) {
            PersistentTree<String, Integer> tree = TreeFactory.createTree(1, type);
            tree.removeNode(tree.getRoot().getID());

            PersistentTree<String, Integer> loaded = serializer.deserialize(serializer.serialize(tree), type);
            assertNull(loaded.getRoot());
            assertFalse(loaded.dfsIterator().hasNext());
        }
    }

    @Test
    void childOrderIsKept() {
        PersistentTree<String, Integer> tree = TreeFactory.createTree(0, TreeType.N_ARY);
        for (int i = 1; i <= 3; i++) tree.addChild(tree.getRoot().getID(), i);

        PersistentTree<String, Integer> loaded =
                serializer.deserialize(serializer.serialize(tree), TreeType.N_ARY);
        List<Integer> data = loaded.getRoot().getChildren().stream().map(PersistentDataNode::getData).toList();
        assertEquals(List.of(1, 2, 3), data);
    }
}