package de.jost_net.JVerein.gui.parts;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;

class TableContextMenuShortcut
{
  static void install(Table table)
  {
    table.addListener(SWT.KeyDown, event -> {
      if (table.isFocusControl()
          && (event.stateMask & SWT.MODIFIER_MASK) == SWT.ALT
          && (event.keyCode == SWT.CR || event.keyCode == SWT.KEYPAD_CR))
      {
        event.doit = false;
        openMenu(table);
      }
    });
  }

  private static void openMenu(Table table)
  {
    Menu menu = table.getMenu();
    TableItem[] selection = table.getSelection();
    if (menu == null || selection.length == 0)
    {
      return;
    }

    // Synchronize the menu's current object and enabled items with the selection.
    table.notifyListeners(SWT.Selection, new Event());
    if (table.isDisposed() || menu.isDisposed() || selection[0].isDisposed())
    {
      return;
    }
    Rectangle bounds = selection[0].getBounds();
    Point location = table.toDisplay(bounds.x, bounds.y + bounds.height);
    menu.setLocation(location);
    menu.setVisible(true);
  }
}
