package org.pvb.persistenttree.serial;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.*;

import java.util.*;

public class TreeSerializer<K, T> {

    private final ObjectMapper mapper = new ObjectMapper();
    private final JavaType listType;

    public TreeSerializer(Class<T> dataClass) {
        JavaType record = mapper.getTypeFactory().constructParametricType(NodeRecord.class, dataClass);
        listType = mapper.getTypeFactory().constructCollectionType(List.class, record);
    }

    private record Pending<T>(PersistentDataNode<T> node, int parent, int slot) {}

    public String serialize(PersistentTree<K, T> tree) {
        List<NodeRecord<T>> records = new ArrayList<>();
        Deque<Pending<T>> queue = new ArrayDeque<>();
        if (tree.getRoot() != null) queue.add(new Pending<>(tree.getRoot(), -1, 0));

        while (!queue.isEmpty()) {
            Pending<T> p = queue.remove();
            PersistentDataNode<T> node = p.node();
            int index = records.size();
            records.add(new NodeRecord<>(node.getID().id(), p.parent(), p.slot(), node.getData()));

            if (node instanceof BinaryDataNode<T> b) {
                if (b.getLeft() != null) queue.add(new Pending<>(b.getLeft(), index, 0));
                if (b.getRight() != null) queue.add(new Pending<>(b.getRight(), index, 1));
            } else {
                for (PersistentDataNode<T> child : node.getChildren()) {
                    queue.add(new Pending<>(child, index, 0));
                }
            }
        }
        try {
            return mapper.writerFor(listType).writeValueAsString(records);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Serialization failed", e);
        }
    }

    public PersistentTree<K, T> deserialize(String json, TreeType type) {
        List<NodeRecord<T>> records;
        try {
            records = mapper.readValue(json, listType);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Deserialization failed", e);
        }
        return TreeFactory.createTreeFromRoot(build(records, type), type);
    }

    // Parents always precede children, so walking backwards builds children first.
    private PersistentDataNode<T> build(List<NodeRecord<T>> records, TreeType type) {
        Map<Integer, List<PersistentDataNode<T>>> children = new HashMap<>();
        Map<Integer, BinaryDataNode<T>> left = new HashMap<>();
        Map<Integer, BinaryDataNode<T>> right = new HashMap<>();
        PersistentDataNode<T> node = null;

        for (int i = records.size() - 1; i >= 0; i--) {
            NodeRecord<T> r = records.get(i);
            NodeID id = new NodeID(r.id());
            if (type == TreeType.BINARY) {
                BinaryDataNode<T> b = new PBinaryDataNode<>(id, r.data(), left.remove(i), right.remove(i));
                (r.slot() == 0 ? left : right).put(r.parent(), b);
                node = b;
            } else {
                List<PersistentDataNode<T>> kids = children.getOrDefault(i, new ArrayList<>());
                children.remove(i);
                Collections.reverse(kids);
                node = new PDataNode<>(id, r.data(), kids);
                children.computeIfAbsent(r.parent(), k -> new ArrayList<>()).add(node);
            }
        }
        return node;
    }
}