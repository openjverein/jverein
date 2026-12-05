package de.jost_net.JVerein.gui.parts;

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
  void opensMenuOnlyForAltEnterWhenTableHasFocus()
  {
    Table table = mock(Table.class);
    Menu menu = mock(Menu.class);
    TableItem item = mock(TableItem.class);
    when(table.getMenu()).thenReturn(menu);
    when(table.getSelection()).thenReturn(new TableItem[] { item });
    when(item.getBounds()).thenReturn(new Rectangle(10, 20, 80, 15));
    when(table.toDisplay(10, 35)).thenReturn(new Point(110, 135));
    when(table.isFocusControl()).thenReturn(false);
    TableContextMenuShortcut.install(table);

    ArgumentCaptor<Listener> captor = ArgumentCaptor.forClass(Listener.class);
    verify(table).addListener(eq(SWT.KeyDown), captor.capture());
    Listener listener = captor.getValue();
    Event event = new Event();
    event.widget = table;
    event.stateMask = SWT.ALT;
    event.keyCode = SWT.CR;
    event.doit = true;
    listener.handleEvent(event);
    assertTrue(event.doit);
    verify(menu, never()).setVisible(true);

    when(table.isFocusControl()).thenReturn(true);
    event.stateMask = 0;
    listener.handleEvent(event);
    assertTrue(event.doit);
    verify(menu, never()).setVisible(true);

    event.stateMask = SWT.ALT;
    listener.handleEvent(event);
    assertFalse(event.doit);
    InOrder order = inOrder(table, menu);
    order.verify(table).notifyListeners(eq(SWT.Selection), any(Event.class));
    order.verify(menu).setLocation(new Point(110, 135));
    order.verify(menu).setVisible(true);

    event.stateMask = SWT.ALT;
    event.keyCode = SWT.KEYPAD_CR;
    event.doit = true;
    listener.handleEvent(event);
    assertFalse(event.doit);
    verify(menu, org.mockito.Mockito.times(2)).setVisible(true);
  }
}
