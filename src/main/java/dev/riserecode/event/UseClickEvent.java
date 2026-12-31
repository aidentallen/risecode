package dev.riserecode.event;

/** The use button was acted on: once per press, even one shorter than a tick, and again while it is held. */
public final class UseClickEvent extends Event {
    public UseClickEvent() { super(false); }
}
