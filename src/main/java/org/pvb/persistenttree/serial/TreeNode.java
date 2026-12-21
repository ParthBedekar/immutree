package org.pvb.persistenttree.serial;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.UUID;

public class TreeNode<T> {
    private final UUID nodeId;
    private final T data;
    private final List<TreeNode<T>> children;

    @JsonCreator
    public TreeNode(
            @JsonProperty("nodeId") UUID nodeId,
            @JsonProperty("data") T data,
            @JsonProperty("children") List<TreeNode<T>> children) {
        this.nodeId = nodeId;
        this.data = data;
        this.children = children;
    }

    public UUID getNodeId() { return nodeId; }
    public T getData() { return data; }
    public List<TreeNode<T>> getChildren() { return children; }
}