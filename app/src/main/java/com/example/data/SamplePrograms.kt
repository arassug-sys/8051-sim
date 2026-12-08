package com.example.data

import com.example.model.IsaInstructionDoc
import com.example.model.ProgramSample
import com.example.model.SimulationSpeed

object SamplePrograms {
  val all: List<ProgramSample> = listOf(
    ProgramSample(
      id = "ex01_16bit_add",
      title = "Ex.No.1: 16 Bit Addition",
      category = "Arithmetic",
      subtitle = "Adds two 16-bit numbers (30H:31H + 32H:33H) into 34H:35H + Carry",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Ex.No.1: 16-Bit Addition
        ; Inputs: (30H:31H) + (32H:33H) -> Output: (34H:35H), Carry -> 36H
        ORG 0000H
        MOV 30H, #2AH      ; Num1 High byte (2AB5H)
        MOV 31H, #0B5H     ; Num1 Low byte
        MOV 32H, #38H      ; Num2 High byte (3874H)
        MOV 33H, #74H      ; Num2 Low byte
        
        CLR C
        MOV A, 31H         ; Load Num1 Low
        ADD A, 33H         ; Add Num2 Low
        MOV 35H, A         ; Store Sum Low in 35H
        MOV A, 30H         ; Load Num1 High
        ADDC A, 32H        ; Add Num2 High + Carry
        MOV 34H, A         ; Store Sum High in 34H
        CLR A
        ADDC A, #00H       ; Capture Carry bit
        MOV 36H, A         ; Store Carry in 36H
        MOV P1, 35H        ; Display Sum Low on Port 1
        SJMP $
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex02_16bit_sub",
      title = "Ex.No.2: 16 Bit Subtraction",
      category = "Arithmetic",
      subtitle = "Subtracts 16-bit numbers (30H:31H - 32H:33H) into 34H:35H + Borrow",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Ex.No.2: 16-Bit Subtraction
        ; Inputs: (30H:31H) - (32H:33H) -> Output: (34H:35H), Borrow -> 36H
        ORG 0000H
        MOV 30H, #54H      ; Num1 High byte (5420H)
        MOV 31H, #20H      ; Num1 Low byte
        MOV 32H, #18H      ; Num2 High byte (1875H)
        MOV 33H, #75H      ; Num2 Low byte
        
        CLR C
        MOV A, 31H         ; Load Num1 Low
        SUBB A, 33H        ; Subtract Num2 Low
        MOV 35H, A         ; Store Diff Low in 35H
        MOV A, 30H         ; Load Num1 High
        SUBB A, 32H        ; Subtract Num2 High - Borrow
        MOV 34H, A         ; Store Diff High in 34H
        CLR A
        ADDC A, #00H       ; Capture Borrow flag
        MOV 36H, A         ; Store Borrow in 36H
        MOV P1, 35H        ; Display Diff Low on Port 1
        SJMP $
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex03_8bit_mul",
      title = "Ex.No.3: 8 Bit Multiplication",
      category = "Arithmetic",
      subtitle = "Multiplies 30H x 31H using MUL AB -> 16-bit product in 32H:33H",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Ex.No.3: 8-Bit Multiplication (MUL AB)
        ; Product: 32H = High Byte (B), 33H = Low Byte (A)
        ORG 0000H
        MOV 30H, #25H      ; Multiplicand (37 decimal)
        MOV 31H, #14H      ; Multiplier   (20 decimal)
        
        MOV A, 30H
        MOV B, 31H
        MUL AB             ; 37 * 20 = 740 (02E4H)
        MOV 32H, B         ; High byte -> 32H (02H)
        MOV 33H, A         ; Low byte  -> 33H (E4H)
        MOV P1, A          ; Low byte on P1 LEDs
        MOV P2, B          ; High byte on P2
        SJMP $
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex04_8bit_div",
      title = "Ex.No.4: 8 Bit Division",
      category = "Arithmetic",
      subtitle = "Divides 30H / 31H using DIV AB -> Quotient in 32H, Remainder in 33H",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Ex.No.4: 8-Bit Division (DIV AB)
        ; Result: 32H = Quotient (A), 33H = Remainder (B)
        ORG 0000H
        MOV 30H, #64H      ; Dividend (100 decimal)
        MOV 31H, #09H      ; Divisor  (9 decimal)
        
        MOV A, 30H
        MOV B, 31H
        DIV AB             ; 100 / 9 = 11 (0BH) rem 1
        MOV 32H, A         ; Quotient  -> 32H
        MOV 33H, B         ; Remainder -> 33H
        MOV P1, A          ; Quotient on P1 LEDs
        MOV P2, B          ; Remainder on P2
        SJMP $
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex05_time_delay",
      title = "Ex.No.5: Time Delay routine",
      category = "Timers & PWM",
      subtitle = "Software nested delay subroutine toggling Port 1 LEDs",
      recommendedSpeed = SimulationSpeed.FAST,
      code = """
        ; Ex.No.5: Time Delay Subroutine
        ; Toggles alternating LEDs on Port 1 using LCALL DELAY
        ORG 0000H
        MOV A, #55H        ; Alternating LED pattern 01010101B
        
        MAIN_LOOP:
        MOV P1, A          ; Drive Port 1 LEDs
        LCALL DELAY        ; Call nested software delay
        CPL A              ; Invert pattern (55H <-> AAH)
        SJMP MAIN_LOOP
        
        DELAY:
        MOV R2, #03H       ; Outer loop count
        OUTER:
        MOV R3, #05H       ; Inner loop count
        INNER:
        DJNZ R3, INNER
        DJNZ R2, OUTER
        RET
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex06_timer_counter",
      title = "Ex.No.6: Timer/Counter",
      category = "Timers & PWM",
      subtitle = "Timer 0 Mode 1 overflow polling toggling Port 1 LEDs",
      recommendedSpeed = SimulationSpeed.FAST,
      code = """
        ; Ex.No.6: Timer/Counter (Timer 0 Mode 1)
        ; Watches TH0:TL0 overflow (TF0) and increments Port 1
        ORG 0000H
        MOV TMOD, #01H     ; Timer 0, Mode 1 (16-bit timer)
        MOV R0, #00H       ; Overflow counter
        
        AGAIN:
        MOV TH0, #0FFH     ; Load initial count FFF0H
        MOV TL0, #0F0H     ; (Overflows after 16 cycles)
        CLR TF0            ; Clear overflow flag
        SETB TR0           ; Start Timer 0
        
        WAIT_OV:
        JNB TF0, WAIT_OV   ; Poll until Timer 0 overflows
        CLR TR0            ; Stop Timer 0
        CLR TF0            ; Clear overflow flag
        
        INC R0             ; Increment P1 binary counter
        MOV P1, R0
        SJMP AGAIN
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex07_keypad",
      title = "Ex.No.7: Interfacing of Keypad",
      category = "Interfacing",
      subtitle = "Scans 4x4 Matrix Keypad on P1 and shows pressed hex key on P2 7-Seg",
      recommendedSpeed = SimulationSpeed.TURBO,
      code = """
        ; Ex.No.7: 4x4 Matrix Keypad Interfacing
        ; Press any key (0-F) on Keypad in I/O Lab!
        ; P1.0-P1.3 = Rows (Out), P1.4-P1.7 = Cols (In)
        ORG 0000H
        SCAN:
        MOV P1, #0FEH      ; Pull Row 0 LOW
        MOV A, P1
        ANL A, #0F0H
        CJNE A, #0F0H, ROW0
        
        MOV P1, #0FDH      ; Pull Row 1 LOW
        MOV A, P1
        ANL A, #0F0H
        CJNE A, #0F0H, ROW1
        
        MOV P1, #0FBH      ; Pull Row 2 LOW
        MOV A, P1
        ANL A, #0F0H
        CJNE A, #0F0H, ROW2
        
        MOV P1, #0F7H      ; Pull Row 3 LOW
        MOV A, P1
        ANL A, #0F0H
        CJNE A, #0F0H, ROW3
        SJMP SCAN
        
        ROW0: MOV R0, #00H
        SJMP FIND_COL
        ROW1: MOV R0, #04H
        SJMP FIND_COL
        ROW2: MOV R0, #08H
        SJMP FIND_COL
        ROW3: MOV R0, #0CH
        
        FIND_COL:
        SWAP A             ; Move column bits to low nibble
        RRC A
        JNC KEY_FOUND      ; Col 0 hit
        INC R0
        RRC A
        JNC KEY_FOUND      ; Col 1 hit
        INC R0
        RRC A
        JNC KEY_FOUND      ; Col 2 hit
        INC R0             ; Col 3 hit
        
        KEY_FOUND:
        MOV 30H, R0        ; Save key code (00H-0FH) in RAM 30H
        MOV DPTR, #SEG_LUT
        MOV A, R0
        MOVC A, @A+DPTR
        MOV P2, A          ; Show key on 7-Segment Display
        SJMP SCAN
        
        ORG 0100H
        SEG_LUT:
        DB 3FH, 06H, 5BH, 4FH, 66H, 6DH, 7DH, 07H
        DB 7FH, 6FH, 77H, 7CH, 39H, 5EH, 79H, 71H
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex08_seven_seg",
      title = "Ex.No.8: Seven Segment LED Display",
      category = "Interfacing",
      subtitle = "Displays 0–9 digits continuously on Port 2 7-Segment Display",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Ex.No.8: Interfacing of Seven Segment LED Display
        ; Uses MOVC A, @A+DPTR lookup table on Port 2
        ORG 0000H
        START:
        MOV DPTR, #SEG_TAB ; Point DPTR to 7-segment table
        MOV R0, #00H       ; Digit index 0..9
        
        NEXT:
        MOV A, R0
        MOVC A, @A+DPTR    ; Fetch 7-seg pattern from ROM
        MOV P2, A          ; Drive 7-Segment LED Display
        MOV P1, R0         ; Mirror BCD value on P1 LEDs
        INC R0
        CJNE R0, #0AH, NEXT
        SJMP START
        
        ORG 0040H
        SEG_TAB:
        DB 3FH, 06H, 5BH, 4FH, 66H, 6DH, 7DH, 07H, 7FH, 6FH
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex09_stepper_motor",
      title = "Ex.No.9: Stepper Motor",
      category = "Interfacing",
      subtitle = "4-phase Stepper Motor on P1.0–P1.3 (toggle P3.0 for CW / CCW)",
      recommendedSpeed = SimulationSpeed.MEDIUM,
      code = """
        ; Ex.No.9: Interfacing of Stepper Motor (P1.0-P1.3)
        ; Flip P3.0 Dip Switch in I/O Lab to reverse direction!
        ORG 0000H
        LOOP:
        JNB P3.0, REV_SEQ  ; If P3.0 = 0, step CCW
        
        ; Clockwise Full-Step Sequence
        MOV P1, #03H
        MOV P1, #06H
        MOV P1, #0CH
        MOV P1, #09H
        SJMP LOOP
        
        REV_SEQ:
        ; Counter-Clockwise Full-Step Sequence
        MOV P1, #09H
        MOV P1, #0CH
        MOV P1, #06H
        MOV P1, #03H
        SJMP LOOP
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex10_dc_motor",
      title = "Ex.No.10: DC Motor",
      category = "Interfacing",
      subtitle = "H-Bridge DC Motor on P1.0/P1.1 controlled by P3.0 (Run) & P3.1 (Dir)",
      recommendedSpeed = SimulationSpeed.MEDIUM,
      code = """
        ; Ex.No.10: Interfacing of DC Motor (L293D H-Bridge)
        ; P1.0 = IN1, P1.1 = IN2
        ; P3.0 Dip Switch: 1=Run, 0=Stop
        ; P3.1 Dip Switch: 1=Forward (CW), 0=Reverse (CCW)
        ORG 0000H
        MOV P3, #0FFH      ; Configure P3 as input switches
        
        POLL:
        JNB P3.0, MOTOR_STOP
        JB P3.1, MOTOR_FWD
        
        ; Reverse (IN1=0, IN2=1)
        MOV P1, #02H
        SJMP POLL
        
        MOTOR_FWD:
        ; Forward (IN1=1, IN2=0)
        MOV P1, #01H
        SJMP POLL
        
        MOTOR_STOP:
        ; Stop / Brake (IN1=0, IN2=0)
        MOV P1, #00H
        SJMP POLL
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex11_adc",
      title = "Ex.No.11: Interfacing of ADC",
      category = "Interfacing",
      subtitle = "Reads ADC0804 analog input from P0 slider to P1 LEDs & RAM 30H",
      recommendedSpeed = SimulationSpeed.FAST,
      code = """
        ; Ex.No.11: Interfacing of ADC (ADC0804)
        ; Adjust the Analog Voltage Slider (0-5V) in I/O Lab!
        ; P0 = 8-bit ADC output, P3.2 = WR pulse
        ORG 0000H
        MOV P0, #0FFH      ; Set Port 0 as input
        
        READ_ADC:
        CLR P3.2           ; Assert ADC WR (Start Conversion)
        SETB P3.2          ; Latch conversion
        NOP
        MOV A, P0          ; Read 8-bit digital ADC value
        MOV 30H, A         ; Store result in RAM 30H
        MOV P1, A          ; Display binary value on P1 LEDs
        MOV P2, A          ; Mirror onto P2
        SJMP READ_ADC
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ex12_pwm",
      title = "Ex.No.12: PWM Waveform Generator",
      category = "Timers & PWM",
      subtitle = "Generates digital PWM on P1.0 and plots waveform in I/O Lab",
      recommendedSpeed = SimulationSpeed.FAST,
      code = """
        ; Ex.No.12: Generate PWM & Verify Waveform on P1.0
        ; Open I/O Lab -> PWM Oscilloscope to inspect wave!
        ; Duty Cycle = ON_TIME / (ON_TIME + OFF_TIME) (~67%)
        ORG 0000H
        PWM_LOOP:
        SETB P1.0          ; Output HIGH
        MOV R2, #06H       ; ON duration (adjust 1..15)
        ON_HOLD:
        DJNZ R2, ON_HOLD
        
        CLR P1.0           ; Output LOW
        MOV R3, #03H       ; OFF duration
        OFF_HOLD:
        DJNZ R3, OFF_HOLD
        SJMP PWM_LOOP
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "uart_hello",
      title = "Demo: UART Serial Terminal",
      category = "Extra Demos",
      subtitle = "Streams 'HELLO 8051!' ASCII characters via SBUF to Serial Console",
      recommendedSpeed = SimulationSpeed.MEDIUM,
      code = """
        ; Extra Demo: UART Serial Transmission via SBUF
        ORG 0000H
        MOV SCON, #50H     ; Mode 1, 8-bit UART
        MOV DPTR, #MSG
        
        TX_LOOP:
        CLR A
        MOVC A, @A+DPTR    ; Read next character
        JZ DONE            ; Stop at null terminator
        CLR TI
        MOV SBUF, A        ; Transmit byte to Serial Terminal
        MOV P1, A          ; Show ASCII binary on P1 LEDs
        WAIT_TX:
        JNB TI, WAIT_TX    ; Wait for TX complete
        INC DPTR
        SJMP TX_LOOP
        
        DONE:
        SJMP $             ; Halt CPU cleanly
        
        MSG:
        DB "HELLO 8051!", 0DH, 0AH, 00H
        END
      """.trimIndent(),
    ),
    ProgramSample(
      id = "ext_mem_lab",
      title = "Demo: External ROM & RAM Lab",
      category = "Extra Demos",
      subtitle = "Copies table from Ext ROM (2000H) to Ext RAM (1000H) & Int RAM",
      recommendedSpeed = SimulationSpeed.SLOW,
      code = """
        ; Extra Demo: External ROM (2000H) -> External RAM (1000H)
        ; Also reads Int RAM 30H as an offset bias (try editing 30H!)
        ORG 0000H
        MOV R0, #00H       ; Index 0..5
        MOV R1, #06H       ; Byte count
        
        COPY_LOOP:
        MOV DPTR, #EXT_TBL ; Point to External ROM 2000H
        MOV A, R0
        MOVC A, @A+DPTR    ; Read byte from External ROM
        ADD A, 30H         ; Add manual bias from Int RAM 30H
        
        MOV DPH, #10H      ; Point DPTR to External RAM 1000H+R0
        MOV DPL, R0
        MOVX @DPTR, A      ; Store into External RAM
        MOV P1, A          ; Show latest value on Port 1
        
        INC R0
        DJNZ R1, COPY_LOOP
        MOV 31H, R0        ; Save copied count in Int RAM 31H
        SJMP $
        
        ORG 2000H          ; Located in External ROM (>0FFFH)
        EXT_TBL:
        DB 10H, 22H, 35H, 48H, 5AH, 7FH
        END
      """.trimIndent(),
    ),
  )

  val isaDocs: List<IsaInstructionDoc> = listOf(
    IsaInstructionDoc("MOV", "Data Transfer", "MOV dst, src", "1–3", "1–2", "None", "Copies 8-bit value (or 16-bit to DPTR) from source to destination.", "MOV A, #55H"),
    IsaInstructionDoc("MOVC", "Data Transfer", "MOVC A, @A+DPTR", "1", "2", "None", "Reads a constant byte from Code ROM using A + DPTR (or PC).", "MOVC A, @A+DPTR"),
    IsaInstructionDoc("MOVX", "Data Transfer", "MOVX A, @DPTR", "1", "2", "None", "Transfers data between Accumulator and External RAM.", "MOVX @DPTR, A"),
    IsaInstructionDoc("PUSH / POP", "Stack", "PUSH direct / POP direct", "2", "2", "None", "Pushes or pops a direct RAM/SFR byte using Stack Pointer SP.", "PUSH ACC"),
    IsaInstructionDoc("XCH", "Data Transfer", "XCH A, Rn/direct/@Ri", "1–2", "1", "None", "Exchanges contents of Accumulator with register or RAM byte.", "XCH A, R0"),
    IsaInstructionDoc("SWAP", "Data Transfer", "SWAP A", "1", "1", "None", "Swaps the upper and lower 4-bit nibbles of Accumulator.", "SWAP A"),
    IsaInstructionDoc("ADD / ADDC", "Arithmetic", "ADD A, src", "1–2", "1", "CY, AC, OV", "Adds operand (and Carry for ADDC) into Accumulator.", "ADD A, #0FH"),
    IsaInstructionDoc("SUBB", "Arithmetic", "SUBB A, src", "1–2", "1", "CY, AC, OV", "Subtracts operand and Carry borrow from Accumulator.", "SUBB A, R1"),
    IsaInstructionDoc("INC / DEC", "Arithmetic", "INC op / DEC op", "1–2", "1–2", "None", "Increments or decrements A, Rn, direct, @Ri, or DPTR.", "INC DPTR"),
    IsaInstructionDoc("MUL AB", "Arithmetic", "MUL AB", "1", "4", "CY=0, OV", "Multiplies unsigned A × B; low byte in A, high byte in B.", "MUL AB"),
    IsaInstructionDoc("DIV AB", "Arithmetic", "DIV AB", "1", "4", "CY=0, OV", "Divides unsigned A ÷ B; quotient in A, remainder in B.", "DIV AB"),
    IsaInstructionDoc("DA A", "Arithmetic", "DA A", "1", "1", "CY", "Adjusts Accumulator after binary addition to valid packed BCD.", "DA A"),
    IsaInstructionDoc("ANL / ORL / XRL", "Logic", "ANL dst, src", "1–3", "1–2", "None", "Bitwise AND, OR, or XOR on Accumulator, direct byte, or Carry.", "ANL P1, #0FH"),
    IsaInstructionDoc("RL / RLC / RR / RRC", "Rotate", "RL A / RRC A", "1", "1", "CY (RLC/RRC)", "Rotates bits of Accumulator left or right (through Carry if C).", "RL A"),
    IsaInstructionDoc("CLR / SETB / CPL", "Bit Ops", "SETB bit / CLR bit", "1–2", "1", "CY if C", "Clears, sets, or complements A, Carry, or any bit-addressable pin.", "SETB P1.0"),
    IsaInstructionDoc("SJMP / LJMP / AJMP", "Branching", "SJMP label", "2–3", "2", "None", "Unconditional jump (short -128..+127, 2K page, or full 64K).", "SJMP LOOP"),
    IsaInstructionDoc("JZ / JNZ / JC / JNC", "Branching", "JZ label", "2", "2", "None", "Jumps relative if Accumulator is zero/non-zero or Carry is 1/0.", "JNZ NEXT"),
    IsaInstructionDoc("JB / JNB / JBC", "Branching", "JB bit, label", "3", "2", "None", "Jumps if bit is set/clear (JBC also clears the bit on jump).", "JNB TI, WAIT"),
    IsaInstructionDoc("CJNE", "Branching", "CJNE op1, op2, rel", "3", "2", "CY", "Compares operands and jumps if not equal; sets CY if op1 < op2.", "CJNE R0, #0AH, LOOP"),
    IsaInstructionDoc("DJNZ", "Branching", "DJNZ Rn/dir, rel", "2–3", "2", "None", "Decrements register or direct byte and jumps if result != 0.", "DJNZ R2, SUM_LOOP"),
    IsaInstructionDoc("LCALL / ACALL / RET", "Subroutine", "LCALL label / RET", "1–3", "2", "None", "Calls subroutine by pushing 16-bit PC onto stack, or returns.", "LCALL DELAY"),
  )
}
