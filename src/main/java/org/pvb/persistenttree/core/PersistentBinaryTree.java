package org.pvb.persistenttree.core;

import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Exceptions.NodeNotFoundException;
import org.pvb.persistenttree.api.Exceptions.NodePositionOccupiedException;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

/**
 * The primary implementation of {@link BinaryTree}, providing a fully persistent binary
 * tree backed by <b>path-copying</b> (structural sharing).
 *
 * <p>A binary tree is a rooted tree in which each node has at most two children,
 * designated <em>left</em> and <em>right</em>. This implementation extends all persistence,
 * versioning, and traversal capabilities of {@link PersistentNTree} while adding
 * binary-specific operations: named child insertion ({@link #addLeftChild},
 * {@link #addRightChild}), direct slot replacement ({@link #setLeft}, {@link #setRight}),
 * and in-order traversal ({@link #inOrderIterator()}).</p>
 *
 * <h2>Persistence via Path-Copying</h2>
 * <p>
 * Every mutating operation recreates only the nodes along the path from the root to the
 * affected node. For example, given the tree:
 * </p>
 * <pre>
 *        A (root)
 *       / \
 *      B   C
 *     /
 *    D
 * </pre>
 * <p>
 * Calling {@code addRightChild(B.getID(), "E")} produces:
 * </p>
 * <pre>
 *        A' (new root)
 *       / \
 *      B'  C         ← C is reused; only A and B are recreated
 *     / \
 *    D   E (new)
 * </pre>
 * <p>
 * The original root {@code A} and node {@code B} are unchanged and still represent
 * the prior version of the tree.
 * </p>
 *
 * <h2>Relation to PersistentNTree</h2>
 * <p>
 * {@code PersistentBinaryTree} does <b>not</b> extend {@link PersistentNTree}; it
 * independently implements {@link BinaryTree} (which itself extends {@link PersistentTree}).
 * The two tree implementations share the same supporting infrastructure:
 * {@link DefaultNodeManager}, {@link DefaultVersionManager}, {@link DfsIterator},
 * and {@link BfsIterator} all operate on {@link PersistentDataNode} and work
 * transparently with {@link PBinaryDataNode}.
 * </p>
 *
 * <h2>Internal State</h2>
 * <ul>
 *   <li>{@link #root} — the root of the current version, typed as
 *       {@link BinaryDataNode} for binary-aware access.</li>
 *   <li>{@link #nodeManager} — a {@link DefaultNodeManager} kept in sync after every
 *       mutation.</li>
 *   <li>{@link #versionManager} — a {@link DefaultVersionManager} for manual snapshots;
 *       not auto-updated.</li>
 * </ul>
 *
 * <h2>Factory Access</h2>
 * <pre>{@code
 * BinaryTree<String, Integer> tree =
 *         (BinaryTree<String, Integer>) TreeFactory.createTree(10, TreeType.BINARY);
 * }</pre>
 *
 * <h2>Performance Characteristics</h2>
 * <ul>
 *   <li>Update: O(n) — full tree search + path copy</li>
 *   <li>Add left/right child: O(n) — full tree search + path copy</li>
 *   <li>Set left/right: O(n) — full tree search + path copy</li>
 *   <li>Remove node: O(n) — full tree scan + path copy</li>
 *   <li>DFS / BFS / in-order traversal: O(n)</li>
 *   <li>Node lookup ({@link NodeManager#getNode}): O(n)</li>
 * </ul>
 *
 * <h2>Thread Safety</h2>
 * <p>
 * This class is <b>not thread-safe</b>. The mutable fields ({@link #root} and the roots
 * inside the managers) are written without synchronization. External locking is required
 * for concurrent use.
 * </p>
 *
 * @param <K> the version key type used by the {@link VersionManager}
 * @param <T> the type of data stored in each node
 *
 * @see BinaryTree
 * @see PBinaryDataNode
 * @see TreeFactory
 */
public class PersistentBinaryTree<K, T> implements BinaryTree<K, T> {

    /** Child ID -> parent ID for every node in the current tree (the root maps to null). */
    private final Map<NodeID, NodeID> parents = new HashMap<>();

    /**
     * The root of the current tree version, typed as {@link BinaryDataNode} so that
     * binary-specific accessors ({@link BinaryDataNode#getLeft()},
     * {@link BinaryDataNode#getRight()}) are available without casting throughout
     * the helper methods.
     */
    BinaryDataNode<T> root;

    /**
     * The {@link DefaultNodeManager} that provides node lookup and predicate search
     * over the current version. Kept in sync with {@link #root} via
     * {@link DefaultNodeManager#updateRoot(PersistentDataNode)} after every mutation.
     */
    NodeManager<T> nodeManager;

    /**
     * The {@link DefaultVersionManager} that stores named snapshots. Not updated
     * automatically — callers must call
     * {@link VersionManager#addVersion(Object, PersistentDataNode)} explicitly.
     */
    VersionManager<K, T> versionManager;

    /**
     * Constructs a new {@code PersistentBinaryTree} with a single root node containing
     * the given data.
     *
     * <p>The initial tree consists of exactly one {@link PBinaryDataNode} (the root)
     * with no left or right child. The root is assigned a randomly generated
     * {@link NodeID}. A {@link DefaultNodeManager} and {@link DefaultVersionManager}
     * are also initialised.</p>
     *
     * <p>This constructor is package-private; use
     * {@link TreeFactory#createTree(Object, org.pvb.persistenttree.api.Enums.TreeType)}
     * to create trees from application code.</p>
     *
     * @param data the data payload for the root node; may be {@code null}
     */
    PersistentBinaryTree(BinaryDataNode<T> existingRoot) {
        this.root = existingRoot;
        this.nodeManager = new DefaultNodeManager<>(existingRoot);
        this.versionManager = new DefaultVersionManager<>();
        index(root, null);
    }

    PersistentBinaryTree(T data) {
        this(NodeID.generateUUID(), data);
    }

    PersistentBinaryTree(NodeID rootId, T data) {
        this.root = new PBinaryDataNode<>(rootId, data);
        this.nodeManager = new DefaultNodeManager<>(root);
        this.versionManager = new DefaultVersionManager<>();
        index(root, null);
    }

    // -------------------------------------------------------------------------
    // Manager accessors
    // -------------------------------------------------------------------------

    /** {@inheritDoc} */
    @Override
    public NodeManager<T> getNodeManager() {
        return nodeManager;
    }

    /** {@inheritDoc} */
    @Override
    public VersionManager<K, T> getVersionManager() {
        return versionManager;
    }

    /** {@inheritDoc} */
    @Override
    public PersistentDataNode<T> getRoot() {
        return root;
    }

    // -------------------------------------------------------------------------
    // Internal sync helper
    // -------------------------------------------------------------------------

    /**
     * Updates both the internal {@link #root} field and the {@link NodeManager}'s root
     * pointer to the given node.
     *
     * <p>This helper is called at the end of every mutating operation to keep
     * {@link #root} and the {@link DefaultNodeManager} in sync. It centralises the
     * two-line update so it cannot be accidentally omitted in any code path.</p>
     *
     * @param newRoot the new root of the current tree version; may be {@code null}
     *                if the root itself was removed
     */
    private void syncRoot(BinaryDataNode<T> newRoot) {
        this.root = newRoot;
        ((DefaultNodeManager<T>) nodeManager).updateRoot(newRoot);
    }

    private void requireNode(NodeID id) {
        if (!parents.containsKey(id)) {
            throw new NodeNotFoundException("Node not found with ID: " + id.id());
        }
    }

    /** IDs from the node at {@code id} up to, but excluding, the root; top first. */
    private Deque<NodeID> pathTo(NodeID id) {
        Deque<NodeID> path = new ArrayDeque<>();
        for (NodeID p = id; p != null; p = parents.get(p)) path.push(p);
        path.pop();
        return path;
    }

    private BinaryDataNode<T> find(NodeID id) {
        BinaryDataNode<T> current = root;
        for (NodeID next : pathTo(id)) current = isLeft(current, next) ? current.getLeft() : current.getRight();
        return current;
    }

    private boolean isLeft(BinaryDataNode<T> parent, NodeID child) {
        return parent.getLeft() != null && parent.getLeft().getID().equals(child);
    }

    /** Path-copies from the root to {@code id}. A null result removes the node. Returns the old node. */
    private BinaryDataNode<T> replace(NodeID id, UnaryOperator<BinaryDataNode<T>> change) {
        Deque<BinaryDataNode<T>> nodes = new ArrayDeque<>();
        Deque<Boolean> wentLeft = new ArrayDeque<>();
        BinaryDataNode<T> current = root;
        for (NodeID next : pathTo(id)) {
            boolean left = isLeft(current, next);
            nodes.push(current);
            wentLeft.push(left);
            current = left ? current.getLeft() : current.getRight();
        }
        BinaryDataNode<T> updated = change.apply(current);
        while (!nodes.isEmpty()) {
            BinaryDataNode<T> node = nodes.pop();
            boolean left = wentLeft.pop();
            updated = new PBinaryDataNode<>(node.getID(), node.getData(),
                    left ? updated : node.getLeft(), left ? node.getRight() : updated);
        }
        syncRoot(updated);
        return current;
    }

    private static <T> BinaryDataNode<T> withChild(BinaryDataNode<T> n, BinaryDataNode<T> child, boolean left) {
        return new PBinaryDataNode<>(n.getID(), n.getData(),
                left ? child : n.getLeft(), left ? n.getRight() : child);
    }

    private NodeID insert(NodeID parentID, NodeID childID, T data, boolean left) {
        if (parents.containsKey(childID)) {
            throw new IllegalArgumentException("Duplicate node ID: " + childID.id());
        }
        replace(parentID, p -> withChild(p, new PBinaryDataNode<>(childID, data), left));
        parents.put(childID, parentID);
        return childID;
    }

    private PersistentDataNode<T> setChild(NodeID parentID, BinaryDataNode<T> child, boolean left) {
        requireNode(parentID);
        BinaryDataNode<T> parent = find(parentID);
        BinaryDataNode<T> old = left ? parent.getLeft() : parent.getRight();

        // Validate before changing anything: incoming IDs must not exist outside the old subtree.
        Set<NodeID> replaced = new HashSet<>();
        walk(old, node -> replaced.add(node.getID()));
        Set<NodeID> incoming = new HashSet<>();
        walk(child, node -> {
            NodeID id = node.getID();
            if (!incoming.add(id) || (parents.containsKey(id) && !replaced.contains(id))) {
                throw new IllegalArgumentException("Duplicate node ID: " + id.id());
            }
        });

        replace(parentID, p -> withChild(p, child, left));
        unindex(old);
        index(child, parentID);
        return root;
    }

    private void walk(PersistentDataNode<T> start, Consumer<PersistentDataNode<T>> visit) {
        if (start == null) return;
        Deque<PersistentDataNode<T>> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            PersistentDataNode<T> node = stack.pop();
            visit.accept(node);
            node.getChildren().forEach(stack::push);
        }
    }

    private void index(PersistentDataNode<T> start, NodeID parentID) {
        if (start == null) return;
        parents.put(start.getID(), parentID);
        walk(start, node ->
                node.getChildren().forEach(c -> parents.put(c.getID(), node.getID())));
    }

    private void unindex(PersistentDataNode<T> start) {
        walk(start, node -> parents.remove(node.getID()));
    }

    // -------------------------------------------------------------------------
    // update
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>
     * Delegates to {@link #updateHelper(NodeID, BinaryDataNode, Object)}. If the
     * returned root is reference-equal to the current root, the node was not found and
     * {@link NodeNotFoundException} is thrown.
     * </p>
     *
     * @throws NodeNotFoundException if no node with {@code id} exists in the tree
     */
    @Override
    public PersistentDataNode<T> update(NodeID id, T data) {
        requireNode(id);
        replace(id, n -> new PBinaryDataNode<>(id, data, n.getLeft(), n.getRight()));
        return root;
    }

    // -------------------------------------------------------------------------
    // addChild (generic — fills left first, then right)
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Fills the <b>left slot first</b>, then the right slot. Throws
     * {@link NodePositionOccupiedException} if both slots are already occupied.</p>
     *
     * @throws NodeNotFoundException         if no node with {@code parentID} exists
     * @throws NodePositionOccupiedException if both child slots of the parent are full
     */
    @Override
    public NodeID addChild(NodeID parentID, T data) {
        return addChildWithId(parentID, NodeID.generateUUID(), data);
    }

    // -------------------------------------------------------------------------
    // addLeftChild
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Delegates to {@link #addLeftHelper(NodeID, Object, BinaryDataNode)}.
     * A {@code null} result means the parent was not found.</p>
     *
     * @throws NodeNotFoundException         if no node with {@code parentID} exists
     * @throws NodePositionOccupiedException if the parent's left slot is already occupied
     */
    @Override
    public NodeID addLeftChild(NodeID parentID, T data) {
        requireNode(parentID);
        if (find(parentID).getLeft() != null) {
            throw new NodePositionOccupiedException(
                    "Left slot is already occupied for node: " + parentID.id());
        }
        return insert(parentID, NodeID.generateUUID(), data, true);
    }

    // -------------------------------------------------------------------------
    // addRightChild
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Delegates to {@link #addRightHelper(NodeID, Object, BinaryDataNode)}.
     * A {@code null} result means the parent was not found.</p>
     *
     * @throws NodeNotFoundException         if no node with {@code parentID} exists
     * @throws NodePositionOccupiedException if the parent's right slot is already occupied
     */
    @Override
    public NodeID addRightChild(NodeID parentID, T data) {
        requireNode(parentID);
        if (find(parentID).getRight() != null) {
            throw new NodePositionOccupiedException(
                    "Right slot is already occupied for node: " + parentID.id());
        }
        return insert(parentID, NodeID.generateUUID(), data, false);
    }

    // -------------------------------------------------------------------------
    // setLeft / setRight
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Delegates to {@link #setLeftHelper(NodeID, BinaryDataNode, BinaryDataNode)}.
     * A {@code null} result means the parent was not found.</p>
     *
     * @throws NodeNotFoundException if no node with {@code parentID} exists in the tree
     */
    @Override
    public PersistentDataNode<T> setLeft(NodeID parentID, BinaryDataNode<T> newLeft) {
        return setChild(parentID, newLeft, true);
    }

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Delegates to {@link #setRightHelper(NodeID, BinaryDataNode, BinaryDataNode)}.
     * A {@code null} result means the parent was not found.</p>
     *
     * @throws NodeNotFoundException if no node with {@code parentID} exists in the tree
     */
    @Override
    public PersistentDataNode<T> setRight(NodeID parentID, BinaryDataNode<T> newRight) {
        return setChild(parentID, newRight, false);
    }

    // -------------------------------------------------------------------------
    // removeNode
    // -------------------------------------------------------------------------

    /** Flag set by {@link #removeHelper} when the target node is found and removed. */
    private boolean lastRemoveFound;

    /**
     * Recursively searches for the node with {@code id} and removes it (along with
     * its entire subtree) from the binary tree.
     *
     * <h4>Algorithm</h4>
     * <ol>
     *   <li>If {@code node} is {@code null}, return {@code null}.</li>
     *   <li>If this node's ID matches {@code id}: set {@link #lastRemoveFound} to
     *       {@code true} and return {@code null} (signals removal to the parent).</li>
     *   <li>Recurse into the left child. If the left child was removed, rebuild this
     *       node with a {@code null} left slot.</li>
     *   <li>Recurse into the right child. If the right child was removed, rebuild this
     *       node with a {@code null} right slot.</li>
     *   <li>If nothing changed, return the original {@code node} (structural sharing).</li>
     * </ol>
     *
     * @param id   the {@link NodeID} of the node to remove
     * @param node the current subtree root
     * @return the updated subtree root, or {@code null} if this node was removed
     */
    private BinaryDataNode<T> removeHelper(NodeID id, BinaryDataNode<T> node) {
        if (node == null) return null;

        if (node.getID().equals(id)) {
            lastRemoveFound = true;
            return null;
        }

        BinaryDataNode<T> newLeft  = removeHelper(id, node.getLeft());
        BinaryDataNode<T> newRight = removeHelper(id, node.getRight());

        if (newLeft == node.getLeft() && newRight == node.getRight()) {
            return node; // nothing changed
        }
        return new PBinaryDataNode<>(node.getID(), node.getData(), newLeft, newRight);
    }

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Resets {@link #lastRemoveFound} to {@code false}, delegates to
     * {@link #removeHelper(NodeID, BinaryDataNode)}, then checks the flag. Throws
     * {@link NodeNotFoundException} if the flag remains {@code false}.</p>
     *
     * @throws NodeNotFoundException if no node with {@code id} exists in the tree
     */
    @Override
    public PersistentDataNode<T> removeNode(NodeID id) {
        requireNode(id);
        unindex(replace(id, n -> null));
        return root;
    }

    /**
     * {@inheritDoc}
     *
     * <h4>Implementation Details</h4>
     * <p>Identical to {@link #removeNode(NodeID)} except the search is limited to the
     * subtree rooted at {@code node}, and the internal tree root and manager are
     * <b>not</b> updated.</p>
     *
     * @throws NodeNotFoundException if no node with {@code id} is found in the subtree
     */
    @Override
    public PersistentDataNode<T> removeNode(NodeID id, PersistentDataNode<T> node) {
        lastRemoveFound = false;
        BinaryDataNode<T> typedNode = (BinaryDataNode<T>) node;
        BinaryDataNode<T> result = removeHelper(id, typedNode);
        if (!lastRemoveFound) {
            throw new NodeNotFoundException("Node not found with ID: " + id.id());
        }
        return result;
    }

    @Override
    public NodeID addChildWithId(NodeID parentID, NodeID childID, T data) {
        requireNode(parentID);
        BinaryDataNode<T> parent = find(parentID);
        if (parent.getLeft() == null) return insert(parentID, childID, data, true);
        if (parent.getRight() == null) return insert(parentID, childID, data, false);
        throw new NodePositionOccupiedException(
                "Both left and right slots are occupied for node: " + parentID.id());
    }

    // -------------------------------------------------------------------------
    // Iterators
    // -------------------------------------------------------------------------

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link DfsIterator} seeded with the current root. The DFS
     * iterator operates on {@link PersistentDataNode#getChildren()}, which for a
     * {@link PBinaryDataNode} returns {@code [left, right]} (omitting {@code null}
     * slots), producing a correct left-to-right pre-order traversal.</p>
     */
    @Override
    public PersistentIterator<T> dfsIterator() {
        return new DfsIterator<>(root);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link DfsIterator} seeded with the provided {@code root}.</p>
     */
    @Override
    public PersistentIterator<T> dfsIterator(PersistentDataNode<T> root) {
        return new DfsIterator<>(root);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link BfsIterator} seeded with the current root.</p>
     */
    @Override
    public PersistentIterator<T> bfsIterator() {
        return new BfsIterator<>(root);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link BfsIterator} seeded with the provided {@code root}.</p>
     */
    @Override
    public PersistentIterator<T> bfsIterator(PersistentDataNode<T> root) {
        return new BfsIterator<>(root);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link InOrderIterator} seeded with the current root.</p>
     */
    @Override
    public PersistentIterator<T> inOrderIterator() {
        return new InOrderIterator<>(root);
    }

    /**
     * {@inheritDoc}
     *
     * <p>Creates a new {@link InOrderIterator} seeded with the provided {@code root}.</p>
     */
    @Override
    public PersistentIterator<T> inOrderIterator(BinaryDataNode<T> root) {
        return new InOrderIterator<>(root);
    }
}