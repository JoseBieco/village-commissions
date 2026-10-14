package com.josebieco.vpmissions.core.state;

/** Whether an offer can be accepted; ALREADY_ACTIVE: a mission of the same template is active (it would be credited twice). */
public enum AcceptResult { OK, NO_SLOT, RANK_TOO_LOW, ALREADY_ACTIVE }
