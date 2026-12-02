package de.jost_net.JVerein.gui.parts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

class TableContextMenuShortcutTest
{
  @Test
  void keyDownOpensMenuForSelectedRowOnlyWithTableFocus()
  {
    Table table = mock(Table.class);
    Display display = mock(Display.class);
    Menu menu = mock(Menu.class);
    TableItem item = mock(TableItem.class);
    when(table.getDisplay()).thenReturn(display);
    when(table.getMenu()).thenReturn(menu);
    when(table.getSelection()).thenReturn(new TableItem[] { item });
    when(item.getBounds()).thenReturn(new Rectangle(10, 20, 80, 15));
    when(table.toDisplay(10, 35)).thenReturn(new Point(110, 135));
    TableContextMenuShortcut.install(table);

    ArgumentCaptor<Listener> captor = ArgumentCaptor.forClass(Listener.class);
    verify(table).addListener(eq(SWT.KeyDown), captor.capture());
    Listener listener = captor.getValue();
    Event event = new Event();
    event.stateMask = SWT.ALT;
    event.keyCode = SWT.CR;
    event.doit = true;
    listener.handleEvent(event);
    verify(menu, never()).setVisible(true);
    assertTrue(event.doit);

    when(table.isFocusControl()).thenReturn(true);
    event.stateMask = 0;
    listener.handleEvent(event);
    verify(menu, never()).setVisible(true);
    event.stateMask = SWT.ALT;
    listener.handleEvent(event);
    assertFalse(event.doit);
    InOrder order = inOrder(table, menu);
    order.verify(table).notifyListeners(eq(SWT.Selection), any(Event.class));
    order.verify(menu).setLocation(new Point(110, 135));
    order.verify(menu).setVisible(true);

    event.keyCode = SWT.KEYPAD_CR;
    event.doit = true;
    listener.handleEvent(event);
    assertFalse(event.doit);
    verify(menu, org.mockito.Mockito.times(2)).setVisible(true);
  }

  @Test
  void traversalIsConsumedBeforeDefaultActionAndFilterIsRemoved()
  {
    Table table = mock(Table.class);
    Display display = mock(Display.class);
    Menu menu = mock(Menu.class);
    when(table.getDisplay()).thenReturn(display);
    when(table.isFocusControl()).thenReturn(true);
    when(table.getMenu()).thenReturn(menu);
    when(table.getSelection()).thenReturn(new TableItem[0]);
    TableContextMenuShortcut.install(table);

    ArgumentCaptor<Listener> filter = ArgumentCaptor.forClass(Listener.class);
    verify(display).addFilter(eq(SWT.Traverse), filter.capture());
    Event event = new Event();
    event.widget = mock(Table.class);
    event.type = SWT.Traverse;
    event.detail = SWT.TRAVERSE_RETURN;
    event.stateMask = SWT.ALT;
    filter.getValue().handleEvent(event);
    assertEquals(SWT.Traverse, event.type);
    event.widget = table;
    when(table.isFocusControl()).thenReturn(false);
    filter.getValue().handleEvent(event);
    assertEquals(SWT.Traverse, event.type);
    when(table.isFocusControl()).thenReturn(true);
    event.stateMask = SWT.ALT | SWT.SHIFT;
    filter.getValue().handleEvent(event);
    assertEquals(SWT.Traverse, event.type);
    event.stateMask = SWT.ALT;
    filter.getValue().handleEvent(event);
    assertEquals(SWT.None, event.type);
    assertEquals(SWT.TRAVERSE_NONE, event.detail);
    assertTrue(event.doit);
    verify(menu, never()).setVisible(true);

    ArgumentCaptor<Listener> dispose = ArgumentCaptor.forClass(Listener.class);
    verify(table).addListener(eq(SWT.Dispose), dispose.capture());
    dispose.getValue().handleEvent(new Event());
    verify(display).removeFilter(SWT.Traverse, filter.getValue());
  }
}
