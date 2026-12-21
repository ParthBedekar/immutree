# ImmuTree — Persistent Tree Engine for Java

A persistent (immutable) tree library for Java, implemented using structural sharing via path-copying.

![Java](https://img.shields.io/badge/Java-21+-orange)
![Build](https://img.shields.io/badge/Build-Maven-blue)
![License](https://img.shields.io/badge/License-MIT-green)
![Status](https://img.shields.io/badge/Status-Active-success)

## Overview

Most tree implementations mutate in place: once a node changes, the prior state is lost. ImmuTree takes a different approach. Every modification produces a new root while leaving previously captured versions intact, without copying the entire structure on each change.

This is achieved through structural sharing, the same principle used by Git and by persistent data structures in languages like Clojure and Scala.

## Persistence and Path-Copying

A persistent data structure never overwrites its own nodes. Instead, ImmuTree uses path-copying: when a node is modified, only the nodes along the path from the root to that node are recreated. Every other subtree is left untouched and shared between versions.

```
Version 1              Version 2
    A                      A'
   / \                    / \
  B   C       →          B'  C
 / \                    / \
D   E                  D'  E
```

This keeps updates proportional to the length of the path, not the size of the tree, and keeps memory overhead low since unaffected subtrees are never duplicated.

## Performance

Each tree keeps a child-to-parent ID index, so an update walks from the node up to the root and copies only that path, instead of searching the whole tree. Numbers below were measured with JMH 1.37 on JDK 21.0.2 (2 forks, `-Xmx2g`), with random updates, and compared against this project's own previous, search-based implementation.

### N-ary tree (balanced 8-ary)

| Nodes | Time per update (before → after) | Allocated per update (before → after) |
|-------|----------------------------------|----------------------------------------|
| 10k   | 185 µs → 0.40 µs                 | 528 KB → 1.1 KB                        |
| 100k  | 2.16 ms → 1.14 µs                | 7.3 MB → 1.3 KB                        |
| 1M    | 15.5 ms → 2.23 µs                | 74 MB → 1.5 KB                         |

The index adds 33–45% memory overhead on N-ary trees across these sizes.

### Binary tree (complete binary tree)

| Nodes | Time per update (before → after) | Allocated per update (before → after) |
|-------|----------------------------------|----------------------------------------|
| 10k   | 57.5 µs → 0.57 µs                | 412 B → 700 B                          |
| 100k  | 1.16 ms → 2.13 µs                | 522 B → 933 B                          |
| 1M    | 6.80 ms → 4.99 µs                | 647 B → 1.41 KB                        |

Binary updates are much faster, but allocate somewhat more per update than the old code, which allocated almost nothing while searching. Index memory overhead has not been measured for binary trees.

Node lookup by ID (`getNode`) and `findAll` are still O(n). Benchmark sources are in `src/test/java/org/pvb/persistenttree/bench/` and raw results are in `benchmarks/`.

## Features

- Persistent N-ary tree
- Persistent binary tree
- Structural sharing for efficient memory use
- Parent-ID index: updates touch only the root-to-node path, not the whole tree
- DFS, BFS, and in-order traversal
- Named version snapshots (`addVersion` / `getVersion`)
- JSON serialization (flat node records; iterative, handles very deep trees)
- Predicate-based node search (`findAll`)
- Node lookup by `NodeID`
- Binary tree structural constraints enforced with dedicated exceptions
- Documented public API

## Installation

```xml
<dependency>
    <groupId>io.github.parthbedekar</groupId>
    <artifactId>immutree</artifactId>
    <version>1.2.0</version>
</dependency>
```

## Usage

### N-ary Tree

```java
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.TreeFactory;

PersistentTree<String, String> tree =
        TreeFactory.createTree("Root", TreeType.N_ARY);

NodeID child1 = tree.addChild(tree.getRoot().getID(), "Child-1");
NodeID child2 = tree.addChild(tree.getRoot().getID(), "Child-2");

tree.getVersionManager().addVersion("v1", tree.getRoot());

        tree.update(child1, "Updated");

PersistentDataNode<String> old =
        tree.getVersionManager().getVersion("v1").orElseThrow();
```

### Binary Tree

```java
import org.pvb.persistenttree.api.*;
import org.pvb.persistenttree.api.Enums.TreeType;
import org.pvb.persistenttree.core.TreeFactory;

BinaryTree<String, Integer> tree =
        (BinaryTree<String, Integer>)
                TreeFactory.<String, Integer>createTree(10, TreeType.BINARY);

NodeID left = tree.addLeftChild(tree.getRoot().getID(), 5);
NodeID right = tree.addRightChild(tree.getRoot().getID(), 15);

tree.addLeftChild(left, 3);
tree.addRightChild(left, 7);
```

## Core Concepts

### TreeFactory

Single entry point for tree creation:

```java
TreeFactory.createTree(data, TreeType.N_ARY);
TreeFactory.createTree(data, TreeType.BINARY);
```

### PersistentTree

Core interface, implemented by both tree types:

- `addChild(...)`
- `update(...)`
- `removeNode(...)`
- `dfsIterator()`
- `bfsIterator()`
- `getVersionManager()`
- `getNodeManager()`

### BinaryTree

Extends `PersistentTree` with:

- `addLeftChild(...)`
- `addRightChild(...)`
- `inOrderIterator()`

### NodeManager

```java
tree.getNodeManager().getNode(id);
tree.getNodeManager().findAll(predicate);
```

### VersionManager

Versions are explicit snapshots: nothing is saved until you call `addVersion`.

```java
tree.getVersionManager().addVersion("v1", root);
tree.getVersionManager().getVersion("v1");
```

## Traversals

| Type     | Order                                     |
|----------|-------------------------------------------|
| DFS      | Root, then children                       |
| BFS      | Level-order                               |
| In-order | Left, then root, then right (binary only) |

## Versioning Example

```java
NodeID a = tree.addChild(tree.getRoot().getID(), "A");
tree.getVersionManager().addVersion("v1", tree.getRoot());

        tree.addChild(tree.getRoot().getID(), "B");

PersistentDataNode<String> old =
        tree.getVersionManager().getVersion("v1").orElseThrow();
```

## Exceptions

- `NodeNotFoundException`
- `NodePositionOccupiedException`

## Thread Safety

| Component | Thread-safe     |
|-----------|-----------------|
| Nodes     | Yes (immutable) |
| Trees     | No              |

## Project Structure

```
org.pvb.persistenttree
├── api      (interfaces, exceptions, enums)
├── core     (tree implementations, iterators, factory)
└── serial   (JSON serialization)
```

## Use Cases

- Undo/redo systems
- Versioned data models
- Compiler ASTs
- Collaborative editors
- Time-travel debugging

## Roadmap

- Faster `getNode` (index lookup)
- Kotlin support
- Persistent graphs
- Concurrent-safe tree wrapper

## Contributing

Pull requests are welcome. For significant changes, please open an issue first to discuss the proposed change.

## License

MIT License — free to use, modify, and distribute.

## Author

Parth Bedekar