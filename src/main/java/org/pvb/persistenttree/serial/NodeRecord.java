package org.pvb.persistenttree.serial;

import java.util.UUID;

/** One node. parent is its index in the list (-1 for root); slot is 1 for a binary right child. */
record NodeRecord<T>(UUID id, int parent, int slot, T data) {}