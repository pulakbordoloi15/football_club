package models

import play.api.libs.json.{Json, OFormat}

import java.time.Instant

case class User (id:Option[Long],email:String,password:String,createdAt:Instant)

object User {
  implicit val format:OFormat[User]=Json.format[User]
}
