package org.pvb.persistenttree;

import org.junit.jupiter.api.Test;
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.api.Exceptions.NodeNotFoundException;
import org.pvb.persistenttree.api.Exceptions.NodePositionOccupiedException;
import org.pvb.persistenttree.core.PBinaryDataNode;
import org.pvb.persistenttree.core.TreeFactory;

import static org.junit.jupiter.api.Assertions.*;

class BinaryIndexTest {

    private final BinaryTree<String, String> tree =
            (BinaryTree<String, String>) TreeFactory.<String, String>createTree("root", TreeType.BINARY);
    private final NodeID root = tree.getRoot().getID();

    private BinaryDataNode<String> current() {
        return (BinaryDataNode<String>) tree.getRoot();
    }

    @Test
    void oldVersionsNeverChange() {
        NodeID a = tree.addRightChild(root, "a");
        BinaryDataNode<String> before = current();

        tree.update(a, "changed");
        tree.addLeftChild(a, "b");

        assertEquals("a", before.getRight().getData());
        assertNull(before.getRight().getLeft());
        assertEquals("changed", current().getRight().getData());
        assertNull(current().getLeft());
    }

    @Test
    void occupiedSlotsAreRejected() {
        tree.addLeftChild(root, "a");
        assertThrows(NodePositionOccupiedException.class, () -> tree.addLeftChild(root, "x"));
        tree.addChild(root, "b");
        assertThrows(NodePositionOccupiedException.class, () -> tree.addChild(root, "c"));
    }

    @Test
    void setLeftSwapsTheIndexedSubtree() {
        NodeID old = tree.addLeftChild(root, "old");
        NodeID oldChild = tree.addLeftChild(old, "oldChild");
        NodeID fresh = NodeID.generateUUID();
        NodeID freshChild = NodeID.generateUUID();

        tree.setLeft(root, new PBinaryDataNode<>(fresh, "new",
                null, new PBinaryDataNode<>(freshChild, "newChild", null, null)));

        assertThrows(NodeNotFoundException.class, () -> tree.update(oldChild, "x"));
        tree.update(freshChild, "edited");
        assertEquals("edited", current().getLeft().getRight().getData());
    }

    @Test
    void aChildCanBePromotedOverItsParent() {
        NodeID a = tree.addRightChild(root, "a");
        NodeID b = tree.addLeftChild(a, "b");

        tree.setRight(root, current().getRight().getLeft());

        assertThrows(NodeNotFoundException.class, () -> tree.update(a, "x"));
        tree.update(b, "promoted");
        assertEquals("promoted", current().getRight().getData());
    }

    @Test
    void duplicateSubtreeIsRejectedAndNothingChanges() {
        tree.addLeftChild(root, "a");
        PersistentDataNode<String> before = tree.getRoot();

        assertThrows(IllegalArgumentException.class,
                () -> tree.setRight(root, current().getLeft()));
        assertSame(before, tree.getRoot());
    }

    @Test
    void removingASubtreeForgetsAllItsNodes() {
        NodeID a = tree.addLeftChild(root, "a");
        NodeID b = tree.addRightChild(a, "b");

        tree.removeNode(a);

        assertNull(current().getLeft());
        assertThrows(NodeNotFoundException.class, () -> tree.update(b, "x"));
    }
}