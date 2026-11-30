package models

import play.api.libs.json.{Json, OFormat}

case class AuthCredentials (email:String, password:String)

object AuthCredentials {
  implicit val format:OFormat[AuthCredentials]=Json.format[AuthCredentials]
}
