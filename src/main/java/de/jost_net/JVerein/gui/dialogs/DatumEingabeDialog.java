/**********************************************************************
 * 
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
 **********************************************************************/
package de.jost_net.JVerein.gui.dialogs;

import java.util.Date;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Composite;

import de.willuhn.jameica.gui.dialogs.AbstractDialog;
import de.willuhn.jameica.gui.input.DateInput;
import de.willuhn.jameica.gui.parts.ButtonArea;
import de.willuhn.jameica.gui.util.SimpleContainer;
import de.willuhn.jameica.system.OperationCanceledException;

public class DatumEingabeDialog extends AbstractDialog<Date>
{

  private DateInput datumInput;

  private Date datum;

  public DatumEingabeDialog()
  {
    super(AbstractDialog.POSITION_CENTER);
    setSize(400, SWT.DEFAULT);
  }

  @Override
  protected void paint(Composite parent) throws Exception
  {
    SimpleContainer group = new SimpleContainer(parent);

    datumInput = new DateInput();
    datumInput.setMandatory(true);
    group.addLabelPair("Datum", datumInput);

    ButtonArea buttonArea = new ButtonArea();
    buttonArea.addButton("OK", e -> {
      datum = (Date) datumInput.getValue();
      if (datum != null)
      {
        close();
      }
      else
      {
        return;
      }
    }, null, true, "ok.png");
    buttonArea.addButton("Abbrechen", context -> {
      throw new OperationCanceledException();
    }, null, false, "process-stop.png");
    buttonArea.paint(parent);
  }

  @Override
  protected Date getData()
  {
    return datum;
  }
}
