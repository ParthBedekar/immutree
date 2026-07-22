# ImmuTree — Persistent Tree Engine for Java

A persistent (immutable) tree library for Java, implemented using structural sharing via path-copying.

![Java](https://img.shields.io/badge/Java-17+-orange)
![Build](https://img.shields.io/badge/Build-Maven-blue)
![License](https://img.shields.io/badge/License-MIT-green)
![Status](https://img.shields.io/badge/Status-Active-success)

## Overview

Most tree implementations mutate in place: once a node changes, the prior state is lost. ImmuTree takes a different approach. Every modification produces a new version of the tree while preserving all previous versions, without copying the entire structure on each change.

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

This keeps updates proportional to tree depth rather than tree size, and keeps memory overhead low since unaffected subtrees are never duplicated.

## Features

- Persistent N-ary tree
- Persistent binary tree
- Structural sharing for efficient memory use
- DFS, BFS, and in-order traversal
- Version tracking with the ability to retrieve any prior state
- Predicate-based node search (`findAll`)
- Node lookup by `NodeID`
- Binary tree structural constraints enforced with dedicated exceptions
- Documented public API

## Installation

```xml
<dependency>
    <groupId>io.github.ParthBedekar</groupId>
    <artifactId>immutree</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Usage

### N-ary Tree

```java
import io.github.ParthBedekar.api.*;
import io.github.ParthBedekar.api.Enums.TreeType;
import io.github.ParthBedekar.core.TreeFactory;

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

```java
tree.getVersionManager().addVersion("v1", root);
tree.getVersionManager().getVersion("v1");
```

## Traversals

| Type     | Order                                |
|----------|---------------------------------------|
| DFS      | Root, then children                  |
| BFS      | Level-order                          |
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

| Component | Thread-safe |
|-----------|-------------|
| Nodes     | Yes (immutable) |
| Trees     | No |

## Project Structure

```
immutree
├── api
├── core
└── utils
```

## Use Cases

- Undo/redo systems
- Versioned data models
- Compiler ASTs
- Collaborative editors
- Time-travel debugging

## Roadmap

- Kotlin support
- Serialization support
- Persistent graphs
- Concurrent-safe tree wrapper

## Contributing

Pull requests are welcome. For significant changes, please open an issue first to discuss the proposed change.

## License

MIT License — free to use, modify, and distribute.

## Author

Parth Bedekar
