package org.pvb.persistenttree;

import org.junit.jupiter.api.Test;
import org.pvb.persistenttree.api.BinaryDataNode;
import org.pvb.persistenttree.api.BinaryTree;
import org.pvb.persistenttree.api.PersistentTree;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.TreeFactory;
import org.pvb.persistenttree.serial.TreeSerializer;

import static org.junit.jupiter.api.Assertions.*;

class SerializationTest {

    @Test
    void loneRightChildStaysOnTheRight() {
        BinaryTree<String, Integer> tree =
                (BinaryTree<String, Integer>) TreeFactory.<String, Integer>createTree(1, TreeType.BINARY);
        tree.addRightChild(tree.getRoot().getID(), 2);

        TreeSerializer<String, Integer> serializer = new TreeSerializer<>(Integer.class);
        PersistentTree<String, Integer> loaded =
                serializer.deserialize(serializer.serialize(tree), TreeType.BINARY);

        BinaryDataNode<Integer> root = (BinaryDataNode<Integer>) loaded.getRoot();
        assertNull(root.getLeft());
        assertNotNull(root.getRight());
        assertEquals(2, root.getRight().getData());
    }
}