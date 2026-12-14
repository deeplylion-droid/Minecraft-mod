package com.tsunami.item;

import com.tsunami.element.Element;

/** A weapon of an element: its blows count twice against the creatures weak to it (and half against its own). */
public interface ElementalWeapon {
    Element element();
}
