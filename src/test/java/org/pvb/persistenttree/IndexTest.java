package org.pvb.persistenttree;

import org.junit.jupiter.api.Test;
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.api.Exceptions.NodeNotFoundException;
import org.pvb.persistenttree.core.TreeFactory;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.jupiter.api.Assertions.*;

class IndexTest {

    private final PersistentTree<String, String> tree = TreeFactory.createTree("root", TreeType.N_ARY);

    @Test
    void oldVersionsNeverChange() {
        NodeID a = tree.addChild(tree.getRoot().getID(), "a");
        PersistentDataNode<String> before = tree.getRoot();

        tree.update(a, "changed");
        tree.addChild(a, "b");

        assertEquals("a", before.getChildren().get(0).getData());
        assertTrue(before.getChildren().get(0).getChildren().isEmpty());
        assertEquals("changed", tree.getRoot().getChildren().get(0).getData());
    }

    @Test
    void removingASubtreeForgetsAllItsNodes() {
        NodeID a = tree.addChild(tree.getRoot().getID(), "a");
        NodeID b = tree.addChild(a, "b");

        tree.removeNode(a);

        assertTrue(tree.getRoot().getChildren().isEmpty());
        assertThrows(NodeNotFoundException.class, () -> tree.update(b, "x"));
    }

    @Test
    void veryDeepChainCanBeEdited() {
        NodeID last = tree.getRoot().getID();
        for (int i = 0; i < 10_000; i++) last = tree.addChild(last, "n");
        NodeID tail = last;
        assertDoesNotThrow(() -> tree.update(tail, "end"));
    }
}