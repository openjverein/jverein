package de.jost_net.JVerein.gui.dialogs;

import org.eclipse.swt.widgets.Composite;
import de.jost_net.JVerein.gui.control.AbrechnungslaufDetailControl;
import de.jost_net.JVerein.gui.parts.AbrechnungslaufPart;
import de.jost_net.JVerein.rmi.Abrechnungslauf;
import de.willuhn.jameica.gui.parts.ButtonArea;

public class AbrechnungVorschauDialog extends AbstractJVereinDialog<Boolean>
{

  private Boolean returnValue = false;

  private Abrechnungslauf abrechnungslauf;

  public AbrechnungVorschauDialog(Abrechnungslauf abrl)
  {
    super(AbrechnungVorschauDialog.POSITION_CENTER);
    this.abrechnungslauf = abrl;
    super.setSize(1000, 800);
    setTitle("Vorschau Abrechnungslauf");
  }

  @Override
  protected void paintDialog(Composite parent) throws Exception
  {

    AbrechnungslaufDetailControl control = new AbrechnungslaufDetailControl(
        abrechnungslauf);

    new AbrechnungslaufPart(control).paint(parent);

    ButtonArea b = new ButtonArea();
    b.addButton("Abbrechen", context -> onEscape(), null, false,
        "process-stop.png");
    b.addButton("Übernehmen", context -> {
      control.handleStore();
      returnValue = true;
      close();
    }, null, true, "document-save.png");
    b.paint(parent);
  }

  @Override
  protected Boolean getData() throws Exception
  {
    return returnValue;
  }
}
