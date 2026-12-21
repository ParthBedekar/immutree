package org.pvb.persistenttree.serial;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.api.NodeID;
import org.pvb.persistenttree.api.PersistentDataNode;
import org.pvb.persistenttree.api.PersistentTree;
import org.pvb.persistenttree.core.TreeFactory;
import org.pvb.persistenttree.api.BinaryDataNode;
import org.pvb.persistenttree.api.BinaryTree;
import org.pvb.persistenttree.core.PBinaryDataNode;
import java.util.ArrayList;
import java.util.List;

public class TreeSerializer<K, T> {

    private final ObjectMapper objectMapper;
    private final JavaType treeNodeType;

    public TreeSerializer(Class<T> dataClass) {
        this.objectMapper = new ObjectMapper();
        this.treeNodeType = objectMapper.getTypeFactory()
                .constructParametricType(TreeNode.class, dataClass);
    }

    // ── SERIALIZE ──────────────────────────────────────────────────────────

    public String serialize(PersistentTree<K, T> tree) {
        try {
            TreeNode<T> root = toTreeNode(tree.getRoot());
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Serialization failed", e);
        }
    }

    private TreeNode<T> toTreeNode(PersistentDataNode<T> node) {
        if (node == null) return null;
        List<TreeNode<T>> children = new ArrayList<>();
        if (node instanceof BinaryDataNode<T> binary) {
            children.add(toTreeNode(binary.getLeft()));
            children.add(toTreeNode(binary.getRight()));
            return new TreeNode<>(node.getID().id(), node.getData(), children);
        }
        for (PersistentDataNode<T> child : node.getChildren()) {
            children.add(toTreeNode(child));
        }
        return new TreeNode<>(node.getID().id(), node.getData(), children);
    }

    // ── DESERIALIZE ────────────────────────────────────────────────────────

    public PersistentTree<K, T> deserialize(String json, TreeType type) {
        try {
            TreeNode<T> root = objectMapper.readValue(json, treeNodeType);
            return fromTreeNode(root, type);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Deserialization failed", e);
        }
    }

    private PersistentTree<K, T> fromTreeNode(TreeNode<T> root, TreeType type) {
        NodeID rootId = new NodeID(root.getNodeId());
        PersistentTree<K, T> tree = TreeFactory.createTreeWithId(root.getData(), rootId, type);
        if (type == TreeType.BINARY) {
            BinaryTree<K, T> binary = (BinaryTree<K, T>) tree;
            binary.setLeft(rootId, toBinaryNode(root.getChildren().get(0)));
            binary.setRight(rootId, toBinaryNode(root.getChildren().get(1)));
        } else {
            rebuildChildren(tree, rootId, root.getChildren());
        }        return tree;
    }
    private BinaryDataNode<T> toBinaryNode(TreeNode<T> node) {
        if (node == null) return null;
        return new PBinaryDataNode<>(new NodeID(node.getNodeId()), node.getData(),
                toBinaryNode(node.getChildren().get(0)),
                toBinaryNode(node.getChildren().get(1)));
    }
    private void rebuildChildren(PersistentTree<K, T> tree, NodeID parentId, List<TreeNode<T>> children) {
        if (children == null) return;
        for (TreeNode<T> child : children) {
            NodeID childId = new NodeID(child.getNodeId());
            tree.addChildWithId(parentId, childId, child.getData());
            rebuildChildren(tree, childId, child.getChildren());
        }
    }
}