param(
    [Parameter(Mandatory = $true)]
    [string]$SourceEap,

    [Parameter(Mandatory = $true)]
    [string]$OutputEap
)

$ErrorActionPreference = 'Stop'

if (-not [Environment]::Is64BitProcess) {
    # The legacy EAP file uses the 32-bit Jet driver.
} else {
    throw 'Run this script with 32-bit Windows PowerShell.'
}

if (-not (Test-Path -LiteralPath $SourceEap)) {
    throw "Source EAP file not found: $SourceEap"
}

Copy-Item -LiteralPath $SourceEap -Destination $OutputEap -Force

$connectionString = "Driver={Microsoft Access Driver (*.mdb)};Dbq=$OutputEap;Uid=Admin;Pwd=;"
$connection = New-Object System.Data.Odbc.OdbcConnection($connectionString)
$connection.Open()

function Invoke-NonQuery {
    param([string]$Sql, [object[]]$Values = @())
    $command = $connection.CreateCommand()
    $command.CommandText = $Sql
    foreach ($value in $Values) {
        $parameter = $command.Parameters.Add('@p', [System.Data.Odbc.OdbcType]::VarChar)
        if ($null -eq $value -or ([string]$value).Length -eq 0) {
            $parameter.Value = [DBNull]::Value
        } else {
            $parameter.Value = [string]$value
        }
    }
    try {
        return $command.ExecuteNonQuery()
    } catch {
        throw "SQL failed:`n$Sql`n$($_.Exception.Message)"
    }
}

function Invoke-Scalar {
    param([string]$Sql, [object[]]$Values = @())
    $command = $connection.CreateCommand()
    $command.CommandText = $Sql
    foreach ($value in $Values) {
        $parameter = $command.Parameters.Add('@p', [System.Data.Odbc.OdbcType]::VarChar)
        if ($null -eq $value -or ([string]$value).Length -eq 0) {
            $parameter.Value = [DBNull]::Value
        } else {
            $parameter.Value = [string]$value
        }
    }
    return $command.ExecuteScalar()
}

function New-GuidText {
    return '{' + [Guid]::NewGuid().ToString().ToUpperInvariant() + '}'
}

function Add-ModelObject {
    param(
        [string]$Name,
        [ValidateSet('Class', 'Enumeration')][string]$Kind = 'Class',
        [bool]$Abstract = $false,
        [string]$Note = ''
    )
    $guid = New-GuidText
    $now = Get-Date
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_object
    ([Object_Type], [Name], [Author], [Version], [Note], [Package_ID], [Stereotype],
     [CreatedDate], [ModifiedDate], [Status], [Abstract], [Visibility], [ea_guid],
     ParentID, IsRoot, IsLeaf, IsSpec, IsActive)
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @(
        $Kind, $Name, 'OpenAI Codex', '2.0', $Note, 4, '',
        $now, $now, 'Proposed', $(if ($Abstract) { '1' } else { '0' }),
        'Public', $guid, '0', '0', '0', '0', '0'
    ))
    return [int](Invoke-Scalar 'SELECT Object_ID FROM t_object WHERE ea_guid=?' @($guid))
}

function Add-Attribute {
    param(
        [int]$ObjectId,
        [string]$Name,
        [string]$Type,
        [int]$Position,
        [string]$Lower = '1',
        [string]$Upper = '1',
        [string]$Stereotype = '',
        [string]$Default = '',
        [string]$Notes = ''
    )
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_attribute
    ([Object_ID], [Name], [Scope], [Stereotype], [IsStatic], [IsCollection], [IsOrdered],
     [AllowDuplicates], [LowerBound], [UpperBound], [Notes], [Derived], [Pos], [Const],
     [Classifier], [Default], [Type], [ea_guid])
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @(
        $ObjectId, $Name, 'Private', $Stereotype, '0', '0', '0', '0',
        $Lower, $Upper, $Notes, '0', $Position, '0', '0', $Default, $Type,
        (New-GuidText)
    ))
}

function Add-Operation {
    param(
        [int]$ObjectId,
        [string]$Name,
        [string]$ReturnType,
        [int]$Position,
        [bool]$Query = $false,
        [string]$Notes = ''
    )
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_operation
    ([Object_ID], [Name], [Scope], [Type], [IsStatic], [Notes], [Abstract], [Synchronized],
     [Pos], [Const], [Pure], [IsRoot], [IsLeaf], [IsQuery], [ea_guid])
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @(
        $ObjectId, $Name, 'Public', $ReturnType, '0', $Notes, '0', '0',
        $Position, '0', '0', '0', '0', $(if ($Query) { '1' } else { '0' }),
        (New-GuidText)
    ))
}

function Add-Constraint {
    param([int]$ObjectId, [string]$Name, [string]$Notes)
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_objectconstraint ([Object_ID], [Constraint], [ConstraintType], [Weight], [Notes], [Status])
VALUES (?, ?, ?, ?, ?, ?)
'@ -Values @($ObjectId, $Name, 'Invariant', '0', $Notes, 'Approved'))
}

function Add-Connector {
    param(
        [int]$SourceId,
        [int]$DestinationId,
        [ValidateSet('Association', 'Generalization')][string]$Kind,
        [string]$SourceCard = '',
        [string]$DestinationCard = '',
        [string]$SourceRole = '',
        [string]$DestinationRole = '',
        [string]$Name = '',
        [string]$Notes = ''
    )
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_connector
    ([Name], [Direction], [Notes], [Connector_Type], [SourceCard], [SourceAccess],
     DestCard, DestAccess, SourceRole, SourceIsAggregate, DestRole,
     DestIsAggregate, Start_Object_ID, End_Object_ID, SeqNo, HeadStyle,
     LineStyle, RouteStyle, IsBold, LineColor, ea_guid,
     SourceIsNavigable, DestIsNavigable, IsRoot, IsLeaf, IsSpec,
     [IsSignal], [IsStimulus])
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @(
        $Name,
        $(if ($Kind -eq 'Generalization') { 'Source -> Destination' } else { 'Unspecified' }),
        $Notes, $Kind, $SourceCard, 'Public', $DestinationCard, 'Public',
        $SourceRole, '0', $DestinationRole, '0', $SourceId, $DestinationId,
        '0', '0', '0', '0', '0', '-1', (New-GuidText),
        '0', '0', '0', '0', '0', '0', '0'
    ))
}

function Add-Diagram {
    param([string]$Name, [string]$Notes)
    $now = Get-Date
    $guid = New-GuidText
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_diagram
    ([Package_ID], [ParentID], [Diagram_Type], [Name], [Version], [Author], [ShowDetails],
     Notes, AttPub, AttPri, AttPro, Orientation, cx, cy, Scale, CreatedDate,
     ModifiedDate, ShowForeign, ShowBorder, ShowPackageContents, Locked,
     [ea_guid], [TPos])
VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @(
        '4', '0', 'Logical', $Name, '2.0', 'OpenAI Codex', '1', $Notes,
        '1', '1', '1', 'P', '0', '0', '100', $now, $now,
        '1', '1', '0', '0', $guid, '0'
    ))
    return [int](Invoke-Scalar 'SELECT Diagram_ID FROM t_diagram WHERE ea_guid=?' @($guid))
}

function Add-ToDiagram {
    param(
        [int]$DiagramId,
        [int]$ObjectId,
        [int]$Left,
        [int]$Top,
        [int]$Width = 260,
        [int]$Height = 220,
        [int]$Sequence = 1
    )
    $right = $Left + $Width
    $bottom = $Top - $Height
    $duid = [Guid]::NewGuid().ToString('N').Substring(0, 8).ToUpperInvariant()
    [void](Invoke-NonQuery -Sql @'
INSERT INTO t_diagramobjects
    (Diagram_ID, Object_ID, RectTop, RectLeft, RectRight, RectBottom, Sequence, ObjectStyle)
VALUES (?, ?, ?, ?, ?, ?, ?, ?)
'@ -Values @($DiagramId, $ObjectId, $Top, $Left, $right, $bottom, $Sequence, "DUID=$duid;"))
}

try {
    # Remove only the old Logical View model. Other use-case, sequence,
    # component and deployment diagrams in the source repository are preserved.
    $oldIds = @()
    $command = $connection.CreateCommand()
    $command.CommandText = "SELECT Object_ID FROM t_object WHERE Package_ID=4 AND Object_Type IN ('Class','Enumeration')"
    $reader = $command.ExecuteReader()
    while ($reader.Read()) { $oldIds += [int]$reader.GetValue(0) }
    $reader.Close()

    foreach ($id in $oldIds) {
        [void](Invoke-NonQuery 'DELETE FROM t_attribute WHERE Object_ID=?' @($id))
        [void](Invoke-NonQuery 'DELETE FROM t_operation WHERE Object_ID=?' @($id))
        [void](Invoke-NonQuery 'DELETE FROM t_objectconstraint WHERE Object_ID=?' @($id))
        [void](Invoke-NonQuery 'DELETE FROM t_diagramobjects WHERE Object_ID=?' @($id))
        [void](Invoke-NonQuery 'DELETE FROM t_connector WHERE Start_Object_ID=? OR End_Object_ID=?' @($id, $id))
        [void](Invoke-NonQuery 'DELETE FROM t_object WHERE Object_ID=?' @($id))
    }

    # Replace the old class diagram while leaving diagrams in other views intact.
    [void](Invoke-NonQuery "DELETE FROM t_diagramobjects WHERE Diagram_ID=3")
    [void](Invoke-NonQuery "DELETE FROM t_diagramlinks WHERE DiagramID=3")
    [void](Invoke-NonQuery "UPDATE t_diagram SET Name=?, Notes=?, Version=?, ModifiedDate=? WHERE Diagram_ID=3" @(
        'Logical View',
        'Complete UML domain class model aligned with the requested gym-management functions.',
        '2.0', (Get-Date)
    ))

    $classIds = @{}
    $enumIds = @{}

    $classDefinitions = @(
        @{ Name='User'; Abstract=$true; Note='Abstract authenticated system user.'; Attr=@(
            @('id','UUID','1','1'), @('username','String','1','1'), @('passwordHash','String','1','1'),
            @('status','AccountStatus','1','1'), @('fullName','String','1','1'), @('email','String','0','1'),
            @('phoneNumber','String','1','1'), @('avatarUrl','String','0','1'),
            @('createdAt','DateTime','1','1'), @('updatedAt','DateTime','1','1'), @('lastLoginAt','DateTime','0','1')) },
        @{ Name='Member'; Abstract=$false; Note='Gym member account and profile.'; Attr=@(
            @('memberCode','String','1','1'), @('dateOfBirth','Date','0','1'), @('gender','Gender','0','1'),
            @('address','String','0','1'), @('joinedAt','DateTime','1','1')) },
        @{ Name='Staff'; Abstract=$true; Note='Common employee information.'; Attr=@(
            @('employeeCode','String','1','1'), @('hireDate','Date','1','1')) },
        @{ Name='Trainer'; Abstract=$false; Note='Personal trainer profile.'; Attr=@(
            @('specialization','String','1','1'), @('experienceYears','Integer','1','1'),
            @('certificate','String','0','1'), @('biography','String','0','1')) },
        @{ Name='Receptionist'; Abstract=$false; Note='Reception staff who may perform manual check-in.'; Attr=,@('shift','String','0','1') },
        @{ Name='Admin'; Abstract=$false; Note='Administrator who manages accounts and approval workflows.'; Attr=,@('adminLevel','String','0','1') },
        @{ Name='MembershipPackage'; Abstract=$false; Note='Package visible to guests and members.'; Attr=@(
            @('id','UUID','1','1'), @('packageCode','String','1','1'), @('name','String','1','1'),
            @('description','String','1','1'), @('durationDays','Integer','1','1'), @('price','Decimal','1','1'),
            @('ptSessionsIncluded','Integer','1','1'), @('status','PackageStatus','1','1'),
            @('createdAt','DateTime','1','1'), @('updatedAt','DateTime','1','1')) },
        @{ Name='MemberSubscription'; Abstract=$false; Note='A member purchase/activation of a membership package.'; Attr=@(
            @('id','UUID','1','1'), @('purchasedAt','DateTime','1','1'), @('startDate','Date','1','1'),
            @('endDate','Date','1','1'), @('remainingPTSessions','Integer','1','1'),
            @('frozenDaysTotal','Integer','1','1'), @('status','SubscriptionStatus','1','1')) },
        @{ Name='HoldRequest'; Abstract=$false; Note='Member request to freeze a subscription.'; Attr=@(
            @('id','UUID','1','1'), @('submittedAt','DateTime','1','1'), @('requestedStartDate','Date','1','1'),
            @('requestedEndDate','Date','1','1'), @('reason','String','1','1'), @('status','HoldRequestStatus','1','1'),
            @('processedAt','DateTime','0','1'), @('adminNote','String','0','1'), @('rejectionReason','String','0','1')) },
        @{ Name='PTAvailability'; Abstract=$false; Note='Time interval offered by a trainer.'; Attr=@(
            @('id','UUID','1','1'), @('startAt','DateTime','1','1'), @('endAt','DateTime','1','1'),
            @('status','AvailabilityStatus','1','1'), @('createdAt','DateTime','1','1')) },
        @{ Name='Booking'; Abstract=$false; Note='Member appointment request with a trainer.'; Attr=@(
            @('id','UUID','1','1'), @('scheduledStartAt','DateTime','1','1'), @('scheduledEndAt','DateTime','1','1'),
            @('status','BookingStatus','1','1'), @('createdAt','DateTime','1','1'), @('confirmedAt','DateTime','0','1'),
            @('rejectedAt','DateTime','0','1'), @('rejectionReason','String','0','1'),
            @('cancelledAt','DateTime','0','1'), @('cancelReason','String','0','1'), @('completedAt','DateTime','0','1')) },
        @{ Name='TrainingSession'; Abstract=$false; Note='Actual PT session created from a confirmed booking.'; Attr=@(
            @('id','UUID','1','1'), @('actualStartAt','DateTime','0','1'), @('completedAt','DateTime','0','1'),
            @('note','String','0','1'), @('status','TrainingSessionStatus','1','1')) },
        @{ Name='Review'; Abstract=$false; Note='One member review after a completed PT booking.'; Attr=@(
            @('id','UUID','1','1'), @('ratingStars','Integer','1','1'), @('comment','String','0','1'),
            @('createdAt','DateTime','1','1')) },
        @{ Name='QRCodeToken'; Abstract=$false; Note='Short-lived, single-use QR token for gym entry/exit.'; Attr=@(
            @('id','UUID','1','1'), @('tokenHash','String','1','1'), @('generatedAt','DateTime','1','1'),
            @('expiresAt','DateTime','1','1'), @('usedAt','DateTime','0','1'), @('status','QRCodeStatus','1','1')) },
        @{ Name='CheckInRecord'; Abstract=$false; Note='Gym visit record created by QR or receptionist.'; Attr=@(
            @('id','UUID','1','1'), @('checkInTime','DateTime','1','1'), @('checkOutTime','DateTime','0','1'),
            @('method','CheckInMethod','1','1'), @('manualReason','String','0','1')) },
        @{ Name='BodyMeasurement'; Abstract=$false; Note='Body composition result entered by a trainer for a member.'; Attr=@(
            @('id','UUID','1','1'), @('measuredAt','DateTime','1','1'), @('weightKg','Decimal','1','1'),
            @('bodyFatPercent','Decimal','1','1'), @('muscleMassKg','Decimal','1','1'),
            @('bodyWaterPercent','Decimal','1','1'), @('proteinPercent','Decimal','1','1'),
            @('note','String','0','1'), @('createdAt','DateTime','1','1')) },
        @{ Name='Notification'; Abstract=$false; Note='Notification delivered to one user.'; Attr=@(
            @('id','UUID','1','1'), @('type','NotificationType','1','1'), @('title','String','1','1'),
            @('content','String','1','1'), @('isRead','Boolean','1','1'), @('createdAt','DateTime','1','1'),
            @('readAt','DateTime','0','1')) },
        @{ Name='RefreshToken'; Abstract=$false; Note='Revocable login session used to support secure logout.'; Attr=@(
            @('id','UUID','1','1'), @('tokenHash','String','1','1'), @('issuedAt','DateTime','1','1'),
            @('expiresAt','DateTime','1','1'), @('revokedAt','DateTime','0','1'), @('deviceInfo','String','0','1')) }
    )

    foreach ($definition in $classDefinitions) {
        $id = Add-ModelObject -Name $definition.Name -Abstract $definition.Abstract -Note $definition.Note
        $classIds[$definition.Name] = $id
        $position = 0
        foreach ($attribute in $definition.Attr) {
            Add-Attribute -ObjectId $id -Name $attribute[0] -Type $attribute[1] -Position $position -Lower $attribute[2] -Upper $attribute[3]
            $position++
        }
    }

    $enumDefinitions = [ordered]@{
        AccountStatus = @('ACTIVE','LOCKED','DISABLED')
        Gender = @('MALE','FEMALE','OTHER')
        PackageStatus = @('ACTIVE','INACTIVE')
        SubscriptionStatus = @('PENDING','ACTIVE','ON_HOLD','EXPIRED','CANCELLED')
        HoldRequestStatus = @('PENDING','APPROVED','REJECTED','CANCELLED')
        AvailabilityStatus = @('AVAILABLE','BLOCKED')
        BookingStatus = @('PENDING','CONFIRMED','REJECTED','CANCELLED','COMPLETED')
        TrainingSessionStatus = @('SCHEDULED','IN_PROGRESS','COMPLETED','CANCELLED')
        CheckInMethod = @('QR','MANUAL')
        QRCodeStatus = @('ACTIVE','USED','EXPIRED','REVOKED')
        NotificationType = @('SYSTEM','BOOKING','MEMBERSHIP','HOLD_REQUEST','CHECK_IN')
    }

    foreach ($entry in $enumDefinitions.GetEnumerator()) {
        $id = Add-ModelObject -Name $entry.Key -Kind 'Enumeration' -Note "Allowed values for $($entry.Key)."
        $enumIds[$entry.Key] = $id
        $position = 0
        foreach ($literal in $entry.Value) {
            Add-Attribute -ObjectId $id -Name $literal -Type '' -Position $position -Stereotype 'enum'
            $position++
        }
    }

    # Entity behaviour and important domain queries.
    Add-Operation $classIds.User 'canLogin()' 'Boolean' 0 $true 'True only when the account is active.'
    Add-Operation $classIds.MemberSubscription 'isEligible(at: DateTime)' 'Boolean' 0 $true 'Checks status and effective date range.'
    Add-Operation $classIds.MemberSubscription 'consumePTSession()' 'void' 1 $false 'Consumes one included PT session atomically.'
    Add-Operation $classIds.HoldRequest 'approve(by: Admin, at: DateTime)' 'void' 0 $false 'Approves and applies the hold period.'
    Add-Operation $classIds.HoldRequest 'reject(by: Admin, reason: String, at: DateTime)' 'void' 1 $false 'Rejects with an auditable reason.'
    Add-Operation $classIds.PTAvailability 'overlaps(startAt: DateTime, endAt: DateTime)' 'Boolean' 0 $true 'Detects interval overlap.'
    Add-Operation $classIds.Booking 'confirm(at: DateTime)' 'void' 0 $false ''
    Add-Operation $classIds.Booking 'reject(reason: String, at: DateTime)' 'void' 1 $false ''
    Add-Operation $classIds.Booking 'cancel(by: User, reason: String, at: DateTime)' 'void' 2 $false 'Must satisfy cancellation policy.'
    Add-Operation $classIds.Booking 'complete(at: DateTime)' 'void' 3 $false ''
    Add-Operation $classIds.QRCodeToken 'isValid(at: DateTime)' 'Boolean' 0 $true 'Checks expiry, status and ownership.'
    Add-Operation $classIds.CheckInRecord 'checkOut(at: DateTime)' 'void' 0 $false 'Closes an active gym visit.'
    Add-Operation $classIds.Notification 'markAsRead(at: DateTime)' 'void' 0 $false ''
    Add-Operation $classIds.RefreshToken 'revoke(at: DateTime)' 'void' 0 $false 'Supports logout and session revocation.'

    # UML invariants / business rules.
    Add-Constraint $classIds.User 'UniqueLoginIdentifiers' 'username, email (when present), and phoneNumber are unique.'
    Add-Constraint $classIds.MembershipPackage 'ValidPackageValues' 'durationDays > 0 and price >= 0 and ptSessionsIncluded >= 0.'
    Add-Constraint $classIds.MemberSubscription 'ValidSubscriptionPeriod' 'startDate <= endDate and remainingPTSessions >= 0.'
    Add-Constraint $classIds.HoldRequest 'ValidHoldPeriod' 'requestedStartDate <= requestedEndDate and the period is inside the subscription period.'
    Add-Constraint $classIds.PTAvailability 'ValidAvailabilityInterval' 'startAt < endAt.'
    Add-Constraint $classIds.Booking 'NoScheduleConflict' 'No PENDING or CONFIRMED booking may overlap another active booking of the same member or trainer.'
    Add-Constraint $classIds.Booking 'ValidBookingInterval' 'scheduledStartAt < scheduledEndAt and it is contained in the selected availability.'
    Add-Constraint $classIds.Booking 'CancellationPolicy' 'A member cancellation is accepted only before the configured cutoff.'
    Add-Constraint $classIds.Review 'ValidReview' '1 <= ratingStars <= 5; booking must be COMPLETED; at most one review per booking.'
    Add-Constraint $classIds.QRCodeToken 'SingleUseToken' 'An ACTIVE, unexpired token can create at most one check-in record.'
    Add-Constraint $classIds.CheckInRecord 'SingleActiveVisit' 'A member may have at most one record whose checkOutTime is null.'
    Add-Constraint $classIds.CheckInRecord 'ManualCheckInAudit' 'method=MANUAL requires performedBy receptionist; method=QR requires a QR token.'
    Add-Constraint $classIds.BodyMeasurement 'ValidMeasurements' 'All measured numeric values must be non-negative; percentage values are between 0 and 100.'

    # Generalizations.
    Add-Connector $classIds.Member $classIds.User 'Generalization'
    Add-Connector $classIds.Staff $classIds.User 'Generalization'
    Add-Connector $classIds.Trainer $classIds.Staff 'Generalization'
    Add-Connector $classIds.Receptionist $classIds.Staff 'Generalization'
    Add-Connector $classIds.Admin $classIds.Staff 'Generalization'

    # Associations. Multiplicity at each end expresses how many instances of that end
    # may be connected to one instance at the opposite end.
    Add-Connector $classIds.Member $classIds.MemberSubscription 'Association' '1' '0..*' 'member' 'subscriptions'
    Add-Connector $classIds.MembershipPackage $classIds.MemberSubscription 'Association' '1' '0..*' 'package' 'subscriptions'
    Add-Connector $classIds.MemberSubscription $classIds.HoldRequest 'Association' '1' '0..*' 'subscription' 'holdRequests'
    Add-Connector $classIds.Admin $classIds.HoldRequest 'Association' '0..1' '0..*' 'processedBy' 'processedRequests'
    Add-Connector $classIds.Trainer $classIds.PTAvailability 'Association' '1' '0..*' 'trainer' 'availabilitySlots'
    Add-Connector $classIds.Member $classIds.Booking 'Association' '1' '0..*' 'member' 'bookings'
    Add-Connector $classIds.Trainer $classIds.Booking 'Association' '1' '0..*' 'trainer' 'bookings'
    Add-Connector $classIds.MemberSubscription $classIds.Booking 'Association' '1' '0..*' 'subscription' 'bookings'
    Add-Connector $classIds.PTAvailability $classIds.Booking 'Association' '1' '0..1' 'availability' 'booking'
    Add-Connector $classIds.User $classIds.Booking 'Association' '0..1' '0..*' 'cancelledBy' 'cancelledBookings'
    Add-Connector $classIds.Booking $classIds.TrainingSession 'Association' '1' '0..1' 'booking' 'trainingSession'
    Add-Connector $classIds.Booking $classIds.Review 'Association' '1' '0..1' 'booking' 'review'
    Add-Connector $classIds.Member $classIds.QRCodeToken 'Association' '1' '0..*' 'member' 'qrTokens'
    Add-Connector $classIds.Member $classIds.CheckInRecord 'Association' '1' '0..*' 'member' 'checkInRecords'
    Add-Connector $classIds.MemberSubscription $classIds.CheckInRecord 'Association' '1' '0..*' 'subscription' 'checkInRecords'
    Add-Connector $classIds.Receptionist $classIds.CheckInRecord 'Association' '0..1' '0..*' 'performedBy' 'manualCheckIns'
    Add-Connector $classIds.QRCodeToken $classIds.CheckInRecord 'Association' '0..1' '0..1' 'qrToken' 'checkInRecord'
    Add-Connector $classIds.Member $classIds.BodyMeasurement 'Association' '1' '0..*' 'member' 'measurements'
    Add-Connector $classIds.Trainer $classIds.BodyMeasurement 'Association' '1' '0..*' 'enteredBy' 'enteredMeasurements'
    Add-Connector $classIds.TrainingSession $classIds.BodyMeasurement 'Association' '0..1' '0..*' 'trainingSession' 'measurements'
    Add-Connector $classIds.User $classIds.Notification 'Association' '1' '0..*' 'recipient' 'notifications'
    Add-Connector $classIds.User $classIds.RefreshToken 'Association' '1' '0..*' 'user' 'sessions'

    # Keep a single class diagram, matching the structure of the supplied sample.
    $diagramIds = [ordered]@{ Complete = 3 }

    # Master diagram: grouped left-to-right by domain.
    $masterLayout = [ordered]@{
        User=@(1400,0,300,300); Member=@(250,-450,280,210); Staff=@(1400,-450,260,160);
        Trainer=@(850,-750,290,210); Receptionist=@(1400,-750,260,150); Admin=@(1900,-750,250,150);
        RefreshToken=@(2100,0,290,220); Notification=@(2550,0,290,230);
        MembershipPackage=@(0,-1150,320,290); MemberSubscription=@(500,-1150,320,250); HoldRequest=@(1000,-1150,320,280);
        PTAvailability=@(1500,-1150,300,220); Booking=@(2000,-1150,340,350); TrainingSession=@(2550,-1150,300,220); Review=@(3050,-1150,260,190);
        QRCodeToken=@(0,-1800,300,240); CheckInRecord=@(500,-1800,300,230); BodyMeasurement=@(1050,-1800,330,290)
    }
    $seq = 1
    foreach ($entry in $masterLayout.GetEnumerator()) {
        $v=$entry.Value; Add-ToDiagram $diagramIds.Complete $classIds[$entry.Key] $v[0] $v[1] $v[2] $v[3] $seq; $seq++
    }
    $enumX=0; $enumY=-2350
    foreach ($name in $enumDefinitions.Keys) {
        Add-ToDiagram $diagramIds.Complete $enumIds[$name] $enumX $enumY 230 160 $seq
        $seq++; $enumX += 280
        if ($enumX -gt 2800) { $enumX=0; $enumY -= 260 }
    }

    Write-Output "Created: $OutputEap"
    Write-Output "Classes: $($classIds.Count)"
    Write-Output "Enumerations: $($enumIds.Count)"
    Write-Output "Diagrams: $($diagramIds.Count)"
}
finally {
    $connection.Close()
}
