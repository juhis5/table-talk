package app.tabletalk.table

/**
 * Port for the name other participants see for this device.
 *
 * Defined in shared code and implemented by each platform, so the view model stays testable
 * with a fake.
 */
interface DeviceName {
    /** The device's current name; read each time it is needed because the user can rename it. */
    fun current(): String
}
