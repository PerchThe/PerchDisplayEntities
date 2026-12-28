package ever.green.displayentities.command;

import ever.green.displayentities.DisplayEntities;
import ever.green.displayentities.command.DisplayEntities.*;

public class DisplayEntitiesCommand extends AbstractCommand {
    public static DisplayEntitiesCommand instance;

    public DisplayEntitiesCommand() {
        super("DisplayEntities", DisplayEntities.get());
        instance = this;

        this.registerSubCommand(new Create(this));
        this.registerSubCommand(new Select(this));
        this.registerSubCommand(new Deselect(this));
        this.registerSubCommand(new EditorCommand(this));
        this.registerSubCommand(new Delete(this));
        this.registerSubCommand(new ListDisplays(this));
        this.registerSubCommand(new Undo(this));
        this.registerSubCommand(new Redo(this));
        this.registerSubCommand(new Settext(this));
        this.registerSubCommand(new Gettext(this));
        this.registerSubCommand(new Edittext(this));
        this.registerSubCommand(new Setline(this));
        this.registerSubCommand(new Addline(this));
        this.registerSubCommand(new Insertline(this));
        this.registerSubCommand(new Delline(this));
        this.registerSubCommand(new Setitem(this));
        this.registerSubCommand(new Setblock(this));
        this.registerSubCommand(new Rename(this));
        this.registerSubCommand(new Highlight(this));
        this.registerSubCommand(new Flip(this));
    }

    public static DisplayEntitiesCommand get() {
        return instance;
    }

}
