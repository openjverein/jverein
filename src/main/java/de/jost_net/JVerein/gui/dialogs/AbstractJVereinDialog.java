/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the 
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the 
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without 
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See 
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not, 
 * see <http://www.gnu.org/licenses/>.
 *
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.gui.dialogs;

import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Shell;

import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.util.SWTUtil;
import de.willuhn.logging.Logger;

/**
 * Dialog der auch beim Aufruf aus einem modlessDialog diesen als Parent hat.
 */
public abstract class AbstractJVereinDialog<T> extends AbstractDialog<T>
{
  private Composite dialogParent;

  public AbstractJVereinDialog(int position)
  {
    super(position);
  }

  @Override
  protected Shell createShell(Shell parent, int flags)
  {
    Shell activeShell = parent.getDisplay().getActiveShell();
    Shell shell = new Shell(activeShell != null ? activeShell : parent, flags);

    shell.setData("JVereinDialog", this);
    return shell;
  }

  @Override
  protected final void paint(Composite parent) throws Exception
  {
    this.dialogParent = parent;
    paintDialog(parent);
  }

  /**
   * Muss vom abgeleiteten Dialog ueberschrieben werden. In dieser Funktion soll
   * er sich bitte malen. Sie wird anschliessend von open() ausgefuehrt.
   * 
   * @param parent
   * @throws Exception
   */
  protected abstract void paintDialog(Composite parent) throws Exception;

  /**
   * Lädt den kompletten Dialog neu
   */
  public final void reload()
  {

    if (dialogParent == null || dialogParent.isDisposed())
      return;

    try
    {
      SWTUtil.disposeChildren(dialogParent);
      paint(dialogParent);

      Shell shell = getShell();

      int height = shell.getBounds().height;
      int width = shell.getBounds().width;

      shell.pack();
      shell.setSize(width, height);
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Neuladen des Dialogs", e);
    }
  }
}
